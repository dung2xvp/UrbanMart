package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.dto.response.RecipeAiSuggestionsResponse;
import com.haui.UrbanMart.entity.FoodTag;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.repository.ProductListSort;
import com.haui.UrbanMart.repository.ProductRepository;
import com.haui.UrbanMart.service.ProductService;
import com.haui.UrbanMart.service.RecipeAiSuggestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecipeHealthChatHandler implements ChatIntentHandler {

    private static final int MAX_RECIPES = 3;
    private static final int MAX_PRODUCTS = 5;
    private static final Set<String> SEAFOOD_TAGS = Set.of("HAI_SAN", "TOM", "CUA", "CA", "MUC");
    private static final Set<String> SEAFOOD_TERMS = Set.of("hai san", "tom", "cua", "muc", "ghe", "ngao", "hau", "so", "ca ");
    private static final Set<String> MEAT_TAGS = Set.of("THIT", "THIT_BO", "THIT_HEO", "THIT_GA", "GIA_CAM");
    private static final Set<String> MEAT_TERMS = Set.of("thit", "bo ", "heo", "lon", "ga ", "vit", "xuc xich", "gio ", "cha ");

    private final RecipeAiSuggestionService recipeAiSuggestionService;
    private final ProductService productService;
    private final ProductRepository productRepository;
    private final BranchInventoryRepository branchInventoryRepository;

    @Override
    public Set<ChatIntent> supportedIntents() {
        return Set.of(ChatIntent.RECIPE_SUGGESTION, ChatIntent.HEALTH_ALLERGY);
    }

    @Override
    public ChatTurnResult handle(ChatIntentContext context) {
        String combinedUserText = buildCombinedUserText(context);
        DietaryProfile profile = detectDietaryProfile(combinedUserText);

        if (context.intent() == ChatIntent.HEALTH_ALLERGY && isProductHealthQuery(context.request().message())) {
            return handleHealthProductSearch(context, profile);
        }
        return handleRecipeSuggestion(context, profile);
    }

    private ChatTurnResult handleRecipeSuggestion(ChatIntentContext context, DietaryProfile profile) {
        UUID branchId = context.request().branchId();
        RecipeAiSuggestionsResponse ragResponse;
        try {
            ragResponse = recipeAiSuggestionService.suggest(context.request().message());
        } catch (RuntimeException exception) {
            log.warn("Recipe RAG unavailable in chat: {}", exception.getClass().getSimpleName());
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Kho gợi ý món ăn AI tạm thời chưa sẵn sàng. Bạn có thể nêu tên nguyên liệu cụ thể để mình tìm sản phẩm còn hàng tại chi nhánh nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem mặt hàng tươi sống đang giảm giá", "Tìm thịt bò còn hàng")
            );
        }

        List<RecipeAiSuggestionsResponse.Suggestion> rawSuggestions =
                ragResponse == null || ragResponse.suggestions() == null
                        ? List.of()
                        : ragResponse.suggestions();
        if (rawSuggestions.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Mình chưa tìm thấy công thức phù hợp trong kho món ăn hiện tại. Bạn thử mô tả nguyên liệu chính hoặc kiểu món muốn nấu nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Gợi ý bữa tối nhanh gọn", "Xem sản phẩm tươi sống đang giảm giá")
            );
        }

        Set<UUID> allProductIds = rawSuggestions.stream()
                .flatMap(s -> s.ingredients().stream())
                .map(RecipeAiSuggestionsResponse.Ingredient::productId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());

        Map<UUID, Integer> availableMap = allProductIds.isEmpty()
                ? Map.of()
                : branchInventoryRepository.findAllByBranchIdAndProduct_IdIn(branchId, allProductIds)
                .stream()
                .collect(Collectors.toMap(
                        inv -> inv.getProduct().getId(),
                        inv -> Math.max(0, inv.getStockQuantity() - inv.getReservedQuantity())
                ));

        Map<UUID, Set<String>> productTagsById = loadProductTags(allProductIds);

        List<ChatMessageResponse.SuggestedRecipe> mappedRecipes = new ArrayList<>();
        for (RecipeAiSuggestionsResponse.Suggestion suggestion : rawSuggestions) {
            if (violatesDiet(suggestion, productTagsById, profile)) {
                continue;
            }
            List<ChatMessageResponse.SuggestedRecipeIngredient> mappedIngredients = suggestion.ingredients().stream()
                    .map(ing -> {
                        int available = availableMap.getOrDefault(ing.productId(), 0);
                        boolean activeAtBranch = ing.activeProduct() && available > 0;
                        return new ChatMessageResponse.SuggestedRecipeIngredient(
                                ing.productId(),
                                ing.name(),
                                ing.imageUrl(),
                                ing.basePrice(),
                                ing.unit(),
                                ing.quantity(),
                                ing.required(),
                                activeAtBranch
                        );
                    })
                    .toList();

            mappedRecipes.add(new ChatMessageResponse.SuggestedRecipe(
                    suggestion.recipeId(),
                    suggestion.name(),
                    suggestion.category(),
                    suggestion.description(),
                    suggestion.imageUrl(),
                    suggestion.reason(),
                    mappedIngredients
            ));
            if (mappedRecipes.size() == MAX_RECIPES) {
                break;
            }
        }

        if (mappedRecipes.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Các công thức hiện có đều chứa nguyên liệu không phù hợp với yêu cầu ăn uống/dị ứng của bạn. Bạn có thể tìm trực tiếp từng nguyên liệu an toàn để mình lọc giúp nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Tìm rau củ hữu cơ đang bán", "Tìm thực phẩm eat clean")
            );
        }

        Optional<BigDecimal> budget = ChatPriceParser.extractSingleAmount(context.request().message());
        String reply = buildRecipeReply(mappedRecipes, profile, budget.orElse(null));

        return new ChatTurnResult(
                ChatResponseType.RECIPE_LIST,
                reply,
                List.of(),
                mappedRecipes,
                null,
                List.of(),
                List.of(),
                List.of("Xem mã giảm giá cho giỏ hàng", "Gợi ý món ăn khác")
        );
    }

    private ChatTurnResult handleHealthProductSearch(ChatIntentContext context, DietaryProfile profile) {
        UUID branchId = context.request().branchId();
        String normalized = normalize(context.request().message());
        List<String> queries = buildHealthProductQueries(normalized, profile);

        Map<UUID, ProductResponse> found = new LinkedHashMap<>();
        for (String query : queries) {
            List<ProductResponse> page = productService.getProducts(
                    branchId,
                    query,
                    context.request().context() == null ? null : context.request().context().categoryId(),
                    true,
                    null,
                    null,
                    null,
                    true,
                    ProductListSort.NAME_ASC,
                    PageRequest.of(0, 30)
            ).getContent();
            for (ProductResponse p : page) {
                found.putIfAbsent(p.getId(), p);
            }
        }

        if (found.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Hiện chi nhánh chưa có sản phẩm khớp trực tiếp yêu cầu sức khỏe/ăn kiêng bạn nêu. Bạn thử nêu cụ thể nhóm thực phẩm (ví dụ sữa không đường, rau củ hữu cơ, yến mạch) nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Tìm rau củ hữu cơ đang bán", "Gợi ý thực đơn ăn chay")
            );
        }

        Map<UUID, Integer> availableMap = branchInventoryRepository
                .findAllByBranchIdAndProduct_IdIn(branchId, found.keySet())
                .stream()
                .collect(Collectors.toMap(
                        inv -> inv.getProduct().getId(),
                        inv -> Math.max(0, inv.getStockQuantity() - inv.getReservedQuantity())
                ));
        Map<UUID, Set<String>> tagsById = loadProductTags(found.keySet());

        List<ChatMessageResponse.SuggestedProduct> safeProducts = found.values().stream()
                .filter(p -> availableMap.getOrDefault(p.getId(), p.getStockQuantity()) > 0)
                .filter(p -> !violatesProductDiet(p, tagsById.getOrDefault(p.getId(), Set.of()), profile))
                .limit(MAX_PRODUCTS)
                .map(p -> new ChatMessageResponse.SuggestedProduct(
                        p.getId(),
                        p.getSku(),
                        p.getName(),
                        p.getBasePrice(),
                        p.getDisplayPrice(),
                        p.getImageUrl(),
                        p.getUnit(),
                        availableMap.getOrDefault(p.getId(), p.getStockQuantity()),
                        true,
                        ChatMessageResponse.SuggestedProduct.computeBadgeText(p.getBasePrice(), p.getDisplayPrice())
                ))
                .toList();

        if (safeProducts.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Hiện chưa có sản phẩm còn hàng phù hợp tiêu chí sức khỏe/dị ứng của bạn tại chi nhánh này.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Tìm rau củ hữu cơ đang bán", "Gợi ý món ăn an toàn")
            );
        }

        String reply = "Dưới đây là **" + safeProducts.size() + " sản phẩm** phù hợp tiêu chí bạn tìm đang còn hàng tại chi nhánh.\n"
                + "*Lưu ý: Hệ thống chưa lưu bảng dinh dưỡng chi tiết đầy đủ cho mọi sản phẩm; bạn vui lòng kiểm tra thêm thành phần/chỉ số đường trên bao bì trước khi sử dụng.*";

        return new ChatTurnResult(
                ChatResponseType.PRODUCT_LIST,
                reply,
                safeProducts,
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("Gợi ý món ăn phù hợp", "Xem mã giảm giá đang áp dụng")
        );
    }

    private Map<UUID, Set<String>> loadProductTags(Set<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Set<String>> map = new HashMap<>();
        for (Product product : productRepository.findWithFoodTagsByIdIn(productIds)) {
            Set<String> codes = product.getFoodTags() == null
                    ? Set.of()
                    : product.getFoodTags().stream()
                    .map(FoodTag::getCode)
                    .map(code -> code.toUpperCase(Locale.ROOT))
                    .collect(Collectors.toSet());
            map.put(product.getId(), codes);
        }
        return map;
    }

    private static boolean violatesDiet(
            RecipeAiSuggestionsResponse.Suggestion suggestion,
            Map<UUID, Set<String>> productTagsById,
            DietaryProfile profile
    ) {
        if (!profile.avoidSeafood() && !profile.vegetarian()) {
            return false;
        }
        String recipeText = normalize(suggestion.name() + " " + nullToEmpty(suggestion.description())) + " ";
        if (profile.avoidSeafood() && containsAny(recipeText, SEAFOOD_TERMS)) {
            return true;
        }
        if (profile.vegetarian() && (containsAny(recipeText, SEAFOOD_TERMS) || containsAny(recipeText, MEAT_TERMS))) {
            return true;
        }
        for (RecipeAiSuggestionsResponse.Ingredient ing : suggestion.ingredients()) {
            Set<String> tags = productTagsById.getOrDefault(ing.productId(), Set.of());
            String ingText = normalize(nullToEmpty(ing.name())) + " ";
            if (profile.avoidSeafood() && (hasAnyTag(tags, SEAFOOD_TAGS) || containsAny(ingText, SEAFOOD_TERMS))) {
                return true;
            }
            if (profile.vegetarian() && (hasAnyTag(tags, SEAFOOD_TAGS) || hasAnyTag(tags, MEAT_TAGS)
                    || containsAny(ingText, SEAFOOD_TERMS) || containsAny(ingText, MEAT_TERMS))) {
                return true;
            }
        }
        return false;
    }

    private static boolean violatesProductDiet(
            ProductResponse product,
            Set<String> tags,
            DietaryProfile profile
    ) {
        String text = normalize(nullToEmpty(product.getName()) + " " + nullToEmpty(product.getDescription())) + " ";
        if (profile.avoidSeafood() && (hasAnyTag(tags, SEAFOOD_TAGS) || containsAny(text, SEAFOOD_TERMS))) {
            return true;
        }
        if (profile.vegetarian() && (hasAnyTag(tags, SEAFOOD_TAGS) || hasAnyTag(tags, MEAT_TAGS)
                || containsAny(text, SEAFOOD_TERMS) || containsAny(text, MEAT_TERMS))) {
            return true;
        }
        return false;
    }

    private static String buildRecipeReply(
            List<ChatMessageResponse.SuggestedRecipe> recipes,
            DietaryProfile profile,
            BigDecimal budget
    ) {
        StringBuilder sb = new StringBuilder("Mình gợi ý **")
                .append(recipes.size())
                .append(" món ăn** phù hợp (đã đối chiếu tồn kho nguyên liệu tại chi nhánh):");
        if (profile.avoidSeafood()) {
            sb.append("\n- Đã lọc bỏ các món có chứa hải sản để đảm bảo an toàn dị ứng.");
        }
        if (profile.vegetarian()) {
            sb.append("\n- Đã lọc theo chế độ ăn chay.");
        }
        if (budget != null && budget.compareTo(BigDecimal.ZERO) > 0) {
            sb.append("\n- Ngân sách tham khảo: **").append(formatVnd(budget)).append("**.");
        }
        return sb.toString();
    }

    private static List<String> buildHealthProductQueries(String normalized, DietaryProfile profile) {
        List<String> queries = new ArrayList<>();
        if (normalized.contains("sua")) {
            queries.add("không đường");
            queries.add("sữa");
        }
        if (normalized.contains("banh") || normalized.contains("keo")) {
            queries.add("không đường");
            queries.add("ít đường");
        }
        if (normalized.contains("eat clean") || normalized.contains("it calo") || normalized.contains("giam can")) {
            queries.add("hữu cơ");
            queries.add("rau");
            queries.add("yến mạch");
        }
        if (profile.vegetarian()) {
            queries.add("chay");
            queries.add("rau");
        }
        if (queries.isEmpty()) {
            queries.add("không đường");
            queries.add("hữu cơ");
        }
        return queries.stream().distinct().limit(3).toList();
    }

    private static boolean isProductHealthQuery(String message) {
        String normalized = normalize(message);
        boolean asksRecipe = normalized.contains("mon an") || normalized.contains("thuc don")
                || normalized.contains("nau") || normalized.contains("cong thuc");
        boolean asksProduct = normalized.contains("thuc pham") || normalized.contains("san pham")
                || normalized.contains("banh") || normalized.contains("keo")
                || normalized.contains("sua") || normalized.contains("eat clean")
                || normalized.contains("tieu duong") || normalized.contains("it calo");
        return asksProduct && !asksRecipe;
    }

    private static String buildCombinedUserText(ChatIntentContext context) {
        StringBuilder sb = new StringBuilder();
        for (ChatHistoryEntry entry : context.recentHistory()) {
            if ("USER".equalsIgnoreCase(entry.sender())) {
                sb.append(entry.text()).append(' ');
            }
        }
        sb.append(context.request().message());
        return sb.toString();
    }

    private static DietaryProfile detectDietaryProfile(String text) {
        String normalized = normalize(text);
        boolean avoidSeafood = normalized.contains("di ung hai san")
                || normalized.contains("di ung tom")
                || normalized.contains("di ung cua")
                || normalized.contains("di ung ca");
        boolean vegetarian = normalized.contains("an chay") || normalized.contains("ngay ram");
        return new DietaryProfile(avoidSeafood, vegetarian);
    }

    private static boolean hasAnyTag(Set<String> productTags, Set<String> forbidden) {
        for (String tag : productTags) {
            if (forbidden.contains(tag)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String text, Set<String> terms) {
        for (String term : terms) {
            if (text.contains(term)) {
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
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + "đ";
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    record DietaryProfile(boolean avoidSeafood, boolean vegetarian) {
    }
}
