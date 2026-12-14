package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.repository.ProductListSort;
import com.haui.UrbanMart.service.AiCallLoggingAdvisor;
import com.haui.UrbanMart.service.ProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Slf4j
public class CatalogCommerceChatHandler implements ChatIntentHandler {

    private static final int MAX_SEARCH_PRODUCTS = 5;
    private static final int MAX_COMPARE_PRODUCTS = 3;
    private static final int MAX_DETAIL_PRODUCTS = 3;
    private static final int MAX_SQL_ROWS = 50;
    private static final Set<String> STOP_WORDS = Set.of(
            "tim", "giup", "minh", "toi", "cac", "loai", "nhung", "nao", "dang", "ban",
            "tai", "chi", "nhanh", "con", "het", "khong", "hay", "xin", "voi", "thi",
            "la", "o", "va", "de", "cho", "co", "gia", "bao", "nhieu", "san", "pham",
            "ben", "nay", "kia", "cua", "so", "sanh", "khac", "nhau", "the", "thay",
            "dung", "xuat", "xu", "tu", "quan", "duoc", "may", "ngay", "hang",
            "tuoi", "trong", "dong", "lanh", "ngan", "mat", "mua", "nen",
            "lon", "khay", "hop", "goi", "chai", "kg", "gam", "ro", "roi", "duoi", "tren",
            "den", "ap", "chao", "cao", "nhat", "tot", "hon"
    );
    private static final String DETAIL_PROMPT = """
            Bạn là Trợ lý AI UrbanMart. Trả lời câu hỏi chi tiết sản phẩm CHỈ dựa trên JSON dữ liệu thật được cung cấp
            (name, brandName, categoryName, unit, basePrice, displayPrice, dailyFresh, description, inStock, availableQuantity).
            - dailyFresh=true nghĩa là hàng tươi trong ngày; dailyFresh=false không đồng nghĩa đông lạnh trừ khi description ghi rõ.
            - Nếu thông tin khách hỏi (xuất xứ, hạn sử dụng, số ngày bảo quản, quy cách...) KHÔNG có trong description/dailyFresh,
              phải nói rõ hệ thống hiện chưa có thông tin chi tiết này, tuyệt đối không suy đoán hay tự bịa.
            - Trả lời ngắn gọn bằng tiếng Việt (có thể dùng Markdown nhẹ). Chỉ trả JSON: {"replyText":"..."}.
            """;
    private static final String COMPARE_PROMPT = """
            Bạn là Trợ lý AI UrbanMart. So sánh các sản phẩm CHỈ dựa trên JSON dữ liệu thật được cung cấp.
            Trả JSON: {"replyText":"tóm tắt ngắn gọn gợi ý lựa chọn","extraRows":[["Tiêu chí","Giá trị SP 1","Giá trị SP 2"]]}.
            - extraRows chỉ chứa tối đa 2 tiêu chí thực sự có trong description của các sản phẩm (không lặp lại Giá bán, Thương hiệu, Đơn vị, Tình trạng, Hàng tươi trong ngày).
            - Nếu description không có thông tin so sánh rõ ràng, trả extraRows rỗng []. Không bịa thông số.
            """;

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final ProductService productService;
    private final BranchInventoryRepository branchInventoryRepository;

    public CatalogCommerceChatHandler(
            ChatClient.Builder chatClientBuilder,
            ObjectMapper objectMapper,
            ProductService productService,
            BranchInventoryRepository branchInventoryRepository
    ) {
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
        this.productService = productService;
        this.branchInventoryRepository = branchInventoryRepository;
    }

    @Override
    public Set<ChatIntent> supportedIntents() {
        return Set.of(
                ChatIntent.PRODUCT_SEARCH,
                ChatIntent.PRODUCT_COMPARISON,
                ChatIntent.PRODUCT_DETAIL
        );
    }

    @Override
    public ChatTurnResult handle(ChatIntentContext context) {
        return switch (context.intent()) {
            case PRODUCT_SEARCH -> handleProductSearch(context);
            case PRODUCT_COMPARISON -> handleComparisonOrSubstitute(context);
            case PRODUCT_DETAIL -> handleProductDetail(context);
            default -> throw new IllegalArgumentException("Unsupported intent: " + context.intent());
        };
    }

    private ChatTurnResult handleProductSearch(ChatIntentContext context) {
        UUID branchId = context.request().branchId();
        UUID categoryId = context.request().context() == null ? null : context.request().context().categoryId();
        ChatPriceParser.PriceRange priceRange = ChatPriceParser.extractPriceRange(context.request().message());
        String stripped = ChatPriceParser.stripPriceExpressions(context.request().message());
        List<String> keywords = extractKeywords(stripped);

        Map<UUID, ProductResponse> found = new LinkedHashMap<>();
        if (keywords.isEmpty()) {
            if (!priceRange.isEmpty() || categoryId != null) {
                fetchProducts(branchId, null, categoryId, priceRange.minPrice(), priceRange.maxPrice(), true, found);
            }
        } else {
            for (String keyword : keywords) {
                fetchProducts(branchId, keyword, categoryId, priceRange.minPrice(), priceRange.maxPrice(), true, found);
            }
        }

        List<ScoredProduct> available = toAvailableProducts(branchId, found, true, keywords);
        List<ChatMessageResponse.SuggestedProduct> suggested = available.stream()
                .limit(MAX_SEARCH_PRODUCTS)
                .map(ScoredProduct::suggested)
                .toList();

        if (suggested.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Hiện chi nhánh chưa có sản phẩm còn hàng khớp điều kiện bạn tìm. Bạn thử nới khoảng giá hoặc đổi từ khóa nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem sản phẩm đang giảm giá", "Xem voucher áp dụng")
            );
        }

        String summary = buildSearchReply(suggested, priceRange);
        return new ChatTurnResult(
                ChatResponseType.PRODUCT_LIST,
                summary,
                suggested,
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("So sánh các sản phẩm này", "Xem mã giảm giá áp dụng")
        );
    }

    private ChatTurnResult handleComparisonOrSubstitute(ChatIntentContext context) {
        String normalized = normalize(context.request().message());
        if (containsAny(normalized, "thay the", "dung gi thay", "thit gi thay", "het ")) {
            return handleOutOfStockSubstitute(context);
        }
        return handleProductComparison(context);
    }

    private ChatTurnResult handleOutOfStockSubstitute(ChatIntentContext context) {
        UUID branchId = context.request().branchId();
        List<String> keywords = extractKeywords(context.request().message());
        Map<UUID, ProductResponse> targetMap = new LinkedHashMap<>();
        for (String keyword : keywords) {
            fetchProducts(branchId, keyword, null, null, null, null, targetMap);
        }

        List<ScoredProduct> matchedTargets = toAvailableProducts(branchId, targetMap, false, keywords);
        UUID targetCategoryId = matchedTargets.stream()
                .map(s -> s.raw().getCategoryId())
                .filter(id -> id != null)
                .findFirst()
                .orElse(null);

        if (targetCategoryId == null) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Mình chưa tìm thấy sản phẩm gốc để tra danh mục thay thế tại chi nhánh này. Bạn nêu rõ tên sản phẩm giúp mình nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Tìm thịt tươi còn hàng", "Xem sản phẩm đang giảm giá")
            );
        }

        Set<UUID> excludedIds = matchedTargets.stream()
                .filter(s -> !s.suggested().inStock())
                .map(s -> s.raw().getId())
                .collect(Collectors.toSet());

        Map<UUID, ProductResponse> sameCategory = new LinkedHashMap<>();
        fetchProducts(branchId, null, targetCategoryId, null, null, true, sameCategory);
        List<ChatMessageResponse.SuggestedProduct> substitutes = toAvailableProducts(branchId, sameCategory, true, List.of())
                .stream()
                .filter(s -> !excludedIds.contains(s.raw().getId()))
                .limit(MAX_SEARCH_PRODUCTS)
                .map(ScoredProduct::suggested)
                .toList();

        if (substitutes.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Hiện các sản phẩm cùng danh mục tại chi nhánh này cũng đang tạm hết hàng. Bạn có thể chọn chi nhánh khác gần bạn nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem sản phẩm đang giảm giá", "Gợi ý món ăn khác")
            );
        }

        String categoryName = matchedTargets.get(0).raw().getCategoryName();
        String reply = "Dưới đây là các sản phẩm cùng danh mục"
                + (categoryName == null || categoryName.isBlank() ? "" : " **" + categoryName + "**")
                + " đang còn hàng tại chi nhánh để bạn thay thế:";
        return new ChatTurnResult(
                ChatResponseType.PRODUCT_LIST,
                reply,
                substitutes,
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("So sánh 2 sản phẩm đầu", "Xem công thức phù hợp")
        );
    }

    private ChatTurnResult handleProductComparison(ChatIntentContext context) {
        UUID branchId = context.request().branchId();
        String message = context.request().message();
        List<ScoredProduct> selected = findProductsToCompare(branchId, message);
        if (selected.size() < 2) {
            List<ScoredProduct> fromHistory = findProductsToCompareFromHistory(branchId, context.recentHistory());
            if (fromHistory.size() >= 2) {
                selected = fromHistory;
            }
        }

        if (selected.size() < 2) {
            List<ChatMessageResponse.SuggestedProduct> single = selected.stream()
                    .map(ScoredProduct::suggested)
                    .toList();
            return new ChatTurnResult(
                    single.isEmpty() ? ChatResponseType.TEXT : ChatResponseType.PRODUCT_LIST,
                    single.isEmpty()
                            ? "Mình chưa tìm thấy đủ 2 sản phẩm trong chi nhánh để so sánh. Bạn nêu rõ tên 2 sản phẩm muốn so sánh nhé."
                            : "Mình mới tìm thấy 1 sản phẩm khớp tại chi nhánh. Bạn nêu thêm tên sản phẩm thứ 2 để mình lập bảng so sánh nhé.",
                    single,
                    List.of(),
                    null,
                    List.of(),
                    List.of(),
                    List.of("Xem sản phẩm cùng danh mục")
            );
        }

        List<String> headers = new ArrayList<>();
        headers.add("Tiêu chí");
        selected.forEach(s -> headers.add(s.raw().getName()));

        List<List<String>> rows = buildDeterministicComparisonRows(selected);
        String replyText = buildComparisonFallbackReply(selected);

        ModelComparison aiResult = callComparisonModel(message, selected);
        if (aiResult != null) {
            if (aiResult.replyText() != null && !aiResult.replyText().isBlank()) {
                replyText = aiResult.replyText();
            }
            if (aiResult.extraRows() != null) {
                for (List<String> extraRow : aiResult.extraRows()) {
                    if (extraRow != null && extraRow.size() == headers.size() && rows.size() < 7) {
                        rows.add(extraRow);
                    }
                }
            }
        }

        return new ChatTurnResult(
                ChatResponseType.PRODUCT_COMPARISON,
                replyText,
                selected.stream().map(ScoredProduct::suggested).toList(),
                List.of(),
                new ChatMessageResponse.ComparisonTable(headers, rows),
                List.of(),
                List.of(),
                List.of("Xem mã giảm giá áp dụng", "Gợi ý sản phẩm rẻ hơn")
        );
    }

    private ChatTurnResult handleProductDetail(ChatIntentContext context) {
        UUID branchId = context.request().branchId();
        List<String> keywords = extractKeywords(context.request().message());
        Map<UUID, ProductResponse> found = new LinkedHashMap<>();
        for (String keyword : keywords) {
            fetchProducts(branchId, keyword, null, null, null, null, found);
        }

        List<ScoredProduct> matched = toAvailableProducts(branchId, found, false, keywords)
                .stream()
                .limit(MAX_DETAIL_PRODUCTS)
                .toList();

        if (matched.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Mình chưa tìm thấy sản phẩm bạn hỏi tại chi nhánh này. Bạn ghi rõ tên sản phẩm giúp mình kiểm tra nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Tìm sản phẩm tươi sống", "Xem sản phẩm đang giảm giá")
            );
        }

        String reply = callDetailModel(context.request().message(), matched);
        if (reply == null || reply.isBlank()) {
            reply = buildDetailFallbackReply(matched);
        }

        return new ChatTurnResult(
                ChatResponseType.PRODUCT_LIST,
                reply,
                matched.stream().map(ScoredProduct::suggested).toList(),
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("So sánh với sản phẩm tương tự", "Xem voucher áp dụng")
        );
    }

    private List<ScoredProduct> findProductsToCompare(UUID branchId, String message) {
        String normalized = normalize(message);
        String[] parts = normalized.split("\\b(?:va|voi|hay|so voi)\\b|,");
        Map<UUID, ScoredProduct> picked = new LinkedHashMap<>();

        for (String part : parts) {
            List<String> partKeywords = extractKeywords(part);
            if (partKeywords.isEmpty()) {
                continue;
            }
            Map<UUID, ProductResponse> found = new LinkedHashMap<>();
            for (String kw : partKeywords) {
                fetchProducts(branchId, kw, null, null, null, null, found);
            }
            List<ScoredProduct> ranked = toAvailableProducts(branchId, found, false, partKeywords);
            if (!ranked.isEmpty()) {
                ScoredProduct top = ranked.get(0);
                picked.putIfAbsent(top.raw().getId(), top);
            }
            if (picked.size() == MAX_COMPARE_PRODUCTS) {
                break;
            }
        }

        if (picked.size() < 2) {
            List<String> allKeywords = extractKeywords(message);
            Map<UUID, ProductResponse> found = new LinkedHashMap<>();
            for (String kw : allKeywords) {
                fetchProducts(branchId, kw, null, null, null, null, found);
            }
            for (ScoredProduct candidate : toAvailableProducts(branchId, found, false, allKeywords)) {
                picked.putIfAbsent(candidate.raw().getId(), candidate);
                if (picked.size() == MAX_COMPARE_PRODUCTS) {
                    break;
                }
            }
        }
        return List.copyOf(picked.values());
    }

    private List<ScoredProduct> findProductsToCompareFromHistory(UUID branchId, List<ChatHistoryEntry> recentHistory) {
        if (recentHistory == null || recentHistory.isEmpty()) {
            return List.of();
        }
        for (int i = recentHistory.size() - 1; i >= 0; i--) {
            ChatHistoryEntry entry = recentHistory.get(i);
            if (entry == null || entry.text() == null || entry.text().isBlank()) {
                continue;
            }
            if (entry.type() == ChatResponseType.PRODUCT_LIST || entry.type() == ChatResponseType.PRODUCT_COMPARISON) {
                List<ScoredProduct> candidates = findProductsToCompare(branchId, entry.text());
                if (candidates.size() >= 2) {
                    return candidates;
                }
            }
        }
        for (int i = recentHistory.size() - 1; i >= 0; i--) {
            ChatHistoryEntry entry = recentHistory.get(i);
            if (entry == null || entry.text() == null || entry.text().isBlank()) {
                continue;
            }
            List<ScoredProduct> candidates = findProductsToCompare(branchId, entry.text());
            if (candidates.size() >= 2) {
                return candidates;
            }
        }
        return List.of();
    }

    private void fetchProducts(
            UUID branchId,
            String keyword,
            UUID categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStock,
            Map<UUID, ProductResponse> target
    ) {
        List<ProductResponse> page = productService.getProducts(
                branchId,
                keyword,
                categoryId,
                true,
                null,
                minPrice,
                maxPrice,
                inStock,
                ProductListSort.NAME_ASC,
                PageRequest.of(0, MAX_SQL_ROWS)
        ).getContent();
        for (ProductResponse product : page) {
            target.putIfAbsent(product.getId(), product);
        }
    }

    private List<ScoredProduct> toAvailableProducts(
            UUID branchId,
            Map<UUID, ProductResponse> productsById,
            boolean onlyInStock,
            List<String> keywords
    ) {
        if (productsById.isEmpty()) {
            return List.of();
        }
        Map<UUID, Integer> availableMap = branchInventoryRepository
                .findAllByBranchIdAndProduct_IdIn(branchId, productsById.keySet())
                .stream()
                .collect(Collectors.toMap(
                        inv -> inv.getProduct().getId(),
                        inv -> Math.max(0, inv.getStockQuantity() - inv.getReservedQuantity())
                ));

        List<ScoredProduct> list = new ArrayList<>();
        for (ProductResponse product : productsById.values()) {
            int available = availableMap.getOrDefault(product.getId(), product.getStockQuantity());
            boolean inStock = available > 0;
            if (onlyInStock && !inStock) {
                continue;
            }
            int score = scoreMatch(product, keywords);
            if (!keywords.isEmpty() && score == 0) {
                continue;
            }
            ChatMessageResponse.SuggestedProduct suggested = new ChatMessageResponse.SuggestedProduct(
                    product.getId(),
                    product.getSku(),
                    product.getName(),
                    product.getBasePrice(),
                    product.getDisplayPrice(),
                    product.getImageUrl(),
                    product.getUnit(),
                    available,
                    inStock,
                    ChatMessageResponse.SuggestedProduct.computeBadgeText(
                            product.getBasePrice(),
                            product.getDisplayPrice()
                    )
            );
            list.add(new ScoredProduct(product, suggested, score));
        }

        list.sort(Comparator.comparingInt(ScoredProduct::score).reversed()
                .thenComparing(s -> s.suggested().displayPrice(), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(s -> nullToEmpty(s.raw().getName()), String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    private static int scoreMatch(ProductResponse product, List<String> keywords) {
        if (keywords.isEmpty()) {
            return 1;
        }
        String name = normalize(nullToEmpty(product.getName()));
        String full = normalize(String.join(" ",
                nullToEmpty(product.getName()),
                nullToEmpty(product.getBrandName()),
                nullToEmpty(product.getCategoryName()),
                nullToEmpty(product.getDescription())
        ));
        Set<String> nameTokens = tokenize(name);
        Set<String> fullTokens = tokenize(full);
        int score = 0;
        for (String kw : keywords) {
            if (nameTokens.contains(kw)) {
                score += 3;
            } else if (fullTokens.contains(kw)) {
                score += 1;
            }
        }
        return score;
    }

    private static List<List<String>> buildDeterministicComparisonRows(List<ScoredProduct> products) {
        List<List<String>> rows = new ArrayList<>();

        List<String> priceRow = new ArrayList<>();
        priceRow.add("Giá bán");
        products.forEach(p -> priceRow.add(formatVnd(p.suggested().displayPrice()) + " / " + nullToEmpty(p.raw().getUnit())));
        rows.add(priceRow);

        List<String> brandRow = new ArrayList<>();
        brandRow.add("Thương hiệu");
        products.forEach(p -> brandRow.add(isBlank(p.raw().getBrandName()) ? "Chưa cập nhật" : p.raw().getBrandName()));
        rows.add(brandRow);

        List<String> freshRow = new ArrayList<>();
        freshRow.add("Hàng tươi trong ngày");
        products.forEach(p -> freshRow.add(p.raw().isDailyFresh() ? "Có" : "Không"));
        rows.add(freshRow);

        List<String> stockRow = new ArrayList<>();
        stockRow.add("Tình trạng kho");
        products.forEach(p -> stockRow.add(p.suggested().inStock()
                ? "Còn hàng (" + p.suggested().availableQuantity() + ")"
                : "Tạm hết hàng"));
        rows.add(stockRow);

        return rows;
    }

    private static String buildSearchReply(
            List<ChatMessageResponse.SuggestedProduct> products,
            ChatPriceParser.PriceRange range
    ) {
        StringBuilder sb = new StringBuilder("Mình tìm thấy **")
                .append(products.size())
                .append(" sản phẩm** còn hàng phù hợp");
        if (range.minPrice() != null && range.maxPrice() != null) {
            sb.append(" trong khoảng **").append(formatVnd(range.minPrice()))
                    .append(" – ").append(formatVnd(range.maxPrice())).append("**");
        } else if (range.maxPrice() != null) {
            sb.append(" dưới **").append(formatVnd(range.maxPrice())).append("**");
        } else if (range.minPrice() != null) {
            sb.append(" từ **").append(formatVnd(range.minPrice())).append("** trở lên");
        }
        sb.append(":");
        return sb.toString();
    }

    private static String buildComparisonFallbackReply(List<ScoredProduct> products) {
        String names = products.stream().map(p -> "**" + p.raw().getName() + "**").collect(Collectors.joining(" và "));
        return "Dưới đây là bảng so sánh nhanh giữa " + names + " dựa trên thông tin hiện có tại chi nhánh:";
    }

    private static String buildDetailFallbackReply(List<ScoredProduct> products) {
        StringBuilder sb = new StringBuilder();
        for (ScoredProduct item : products) {
            ProductResponse p = item.raw();
            sb.append("- **").append(p.getName()).append("**: ")
                    .append(formatVnd(item.suggested().displayPrice())).append("/").append(nullToEmpty(p.getUnit()))
                    .append(p.isDailyFresh() ? " (Hàng tươi trong ngày)." : ".");
            if (!isBlank(p.getDescription())) {
                sb.append(" ").append(p.getDescription().trim());
            } else {
                sb.append(" Hệ thống hiện chưa có mô tả chi tiết về xuất xứ hoặc hướng dẫn bảo quản cho sản phẩm này.");
            }
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    private ModelComparison callComparisonModel(String message, List<ScoredProduct> products) {
        try {
            Map<String, Object> payload = Map.of(
                    "message", message,
                    "products", products.stream().map(ScoredProduct::raw).toList()
            );
            return chatClient.prompt()
                    .advisors(spec -> spec.param(AiCallLoggingAdvisor.FEATURE_PARAM, "chat-compare"))
                    .system(COMPARE_PROMPT)
                    .user(objectMapper.writeValueAsString(payload))
                    .options(GoogleGenAiChatOptions.builder().maxOutputTokens(512))
                    .call()
                    .entity(ModelComparison.class);
        } catch (RuntimeException exception) {
            log.warn("Comparison AI fallback to deterministic table: {}", exception.getClass().getSimpleName());
            return null;
        }
    }

    private String callDetailModel(String message, List<ScoredProduct> products) {
        try {
            Map<String, Object> payload = Map.of(
                    "message", message,
                    "products", products.stream().map(ScoredProduct::raw).toList()
            );
            ModelReply reply = chatClient.prompt()
                    .advisors(spec -> spec.param(AiCallLoggingAdvisor.FEATURE_PARAM, "chat-detail"))
                    .system(DETAIL_PROMPT)
                    .user(objectMapper.writeValueAsString(payload))
                    .options(GoogleGenAiChatOptions.builder().maxOutputTokens(512))
                    .call()
                    .entity(ModelReply.class);
            return reply == null ? null : reply.replyText();
        } catch (RuntimeException exception) {
            log.warn("Product detail AI fallback to deterministic summary: {}", exception.getClass().getSimpleName());
            return null;
        }
    }

    static List<String> extractKeywords(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Set<String> seen = new HashSet<>();
        List<String> keywords = new ArrayList<>();
        for (String token : normalize(text).replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split("\\s+")) {
            if (token.isBlank() || token.length() == 1 || STOP_WORDS.contains(token) || !seen.add(token)) {
                continue;
            }
            keywords.add(token);
            if (keywords.size() == 4) {
                break;
            }
        }
        return keywords;
    }

    private static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        for (String token : text.replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split("\\s+")) {
            if (!token.isBlank()) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static boolean containsAny(String text, String... keys) {
        for (String key : keys) {
            if (text.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String formatVnd(BigDecimal amount) {
        if (amount == null) {
            return "Chưa có giá";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + "đ";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    record ScoredProduct(
            ProductResponse raw,
            ChatMessageResponse.SuggestedProduct suggested,
            int score
    ) {
    }

    public record ModelReply(String replyText) {
    }

    public record ModelComparison(String replyText, List<List<String>> extraRows) {
    }
}
