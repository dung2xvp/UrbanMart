package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.dto.response.VoucherIneligibilityReason;
import com.haui.UrbanMart.dto.response.VoucherResponse;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.repository.ProductListSort;
import com.haui.UrbanMart.service.OrderService;
import com.haui.UrbanMart.service.ProductService;
import com.haui.UrbanMart.service.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PromotionVoucherChatHandler implements ChatIntentHandler {

    private static final int MAX_DISCOUNT_PRODUCTS = 5;
    private static final int MAX_VOUCHERS = 5;
    private static final int MAX_SCAN_PRODUCTS = 100;
    private static final int MAX_SCAN_VOUCHERS = 20;
    private static final BigDecimal FREESHIP_NEAR_THRESHOLD = BigDecimal.valueOf(300_000);
    private static final BigDecimal FREESHIP_WIDE_THRESHOLD = BigDecimal.valueOf(500_000);

    private final ProductService productService;
    private final BranchInventoryRepository branchInventoryRepository;
    private final VoucherService voucherService;
    private final OrderService orderService;

    @Override
    public Set<ChatIntent> supportedIntents() {
        return Set.of(ChatIntent.PROMOTION_VOUCHER);
    }

    @Override
    public ChatTurnResult handle(ChatIntentContext context) {
        String normalized = normalize(context.request().message());
        boolean asksVoucherOrFreeship = containsAny(normalized,
                "voucher", "ma giam", "freeship", "free ship", "mua them", "don hang", "gio hang");
        boolean asksDiscountedProducts = !asksVoucherOrFreeship && containsAny(normalized,
                "mat hang", "san pham", "tuoi song", "dang giam gia", "giam gia", "khuyen mai", "uu dai");

        if (asksDiscountedProducts) {
            return handleDiscountedProducts(context, normalized);
        }
        return handleVouchersAndCartOptimization(context, normalized);
    }

    private ChatTurnResult handleDiscountedProducts(ChatIntentContext context, String normalized) {
        UUID branchId = context.request().branchId();
        boolean freshOnly = normalized.contains("tuoi song") || normalized.contains("tuoi");

        List<ProductResponse> products = productService.getProducts(
                branchId,
                null,
                context.request().context() == null ? null : context.request().context().categoryId(),
                true,
                null,
                null,
                null,
                true,
                ProductListSort.NAME_ASC,
                PageRequest.of(0, MAX_SCAN_PRODUCTS)
        ).getContent();

        List<ProductResponse> discounted = products.stream()
                .filter(p -> isDiscounted(p) && (!freshOnly || p.isDailyFresh()))
                .toList();

        if (discounted.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    freshOnly
                            ? "Hiện chi nhánh chưa có mặt hàng tươi sống nào đang giảm giá. Bạn có thể xem thêm các mã voucher đang áp dụng nhé."
                            : "Hiện chi nhánh chưa có sản phẩm nào đang giảm giá trực tiếp. Bạn có thể kiểm tra mã voucher đang áp dụng nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem mã giảm giá đang áp dụng", "Mua thêm bao nhiêu được freeship?")
            );
        }

        Map<UUID, Integer> availableMap = branchInventoryRepository
                .findAllByBranchIdAndProduct_IdIn(
                        branchId,
                        discounted.stream().map(ProductResponse::getId).collect(Collectors.toSet())
                ).stream()
                .collect(Collectors.toMap(
                        inv -> inv.getProduct().getId(),
                        inv -> Math.max(0, inv.getStockQuantity() - inv.getReservedQuantity())
                ));

        List<ChatMessageResponse.SuggestedProduct> suggested = discounted.stream()
                .filter(p -> availableMap.getOrDefault(p.getId(), p.getStockQuantity()) > 0)
                .sorted(Comparator.comparing(
                        (ProductResponse p) -> p.getDiscountPercent() == null ? BigDecimal.ZERO : p.getDiscountPercent(),
                        Comparator.reverseOrder()
                ))
                .limit(MAX_DISCOUNT_PRODUCTS)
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

        if (suggested.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Các sản phẩm giảm giá tại chi nhánh hiện tạm hết hàng khả dụng. Bạn xem thử các mã voucher nhé.",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem mã giảm giá đang áp dụng")
            );
        }

        String reply = freshOnly
                ? "Dưới đây là **" + suggested.size() + " mặt hàng tươi sống** đang giảm giá tại chi nhánh:"
                : "Dưới đây là **" + suggested.size() + " sản phẩm** đang giảm giá tại chi nhánh:";

        return new ChatTurnResult(
                ChatResponseType.PRODUCT_LIST,
                reply,
                suggested,
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("Cho mình xin các mã giảm giá đang áp dụng", "Mua thêm bao nhiêu được freeship?")
        );
    }

    private ChatTurnResult handleVouchersAndCartOptimization(ChatIntentContext context, String normalized) {
        UUID customerId = context.customerId();
        UUID branchId = context.request().branchId();

        OrderService.CartVoucherContext dbCart = orderService.getCartVoucherContext(customerId, branchId);
        Optional<BigDecimal> statedAmount = ChatPriceParser.extractSingleAmount(context.request().message());
        boolean usingHypotheticalAmount = statedAmount.isPresent();

        BigDecimal effectiveTotal;
        if (usingHypotheticalAmount) {
            effectiveTotal = statedAmount.get();
        } else if (dbCart.subtotal() != null && dbCart.subtotal().compareTo(BigDecimal.ZERO) > 0) {
            effectiveTotal = dbCart.subtotal();
        } else if (context.request().context() != null
                && context.request().context().currentCartTotal() != null
                && context.request().context().currentCartTotal().compareTo(BigDecimal.ZERO) > 0) {
            effectiveTotal = context.request().context().currentCartTotal();
        } else {
            effectiveTotal = BigDecimal.ZERO;
        }

        List<VoucherResponse> publicVouchers = voucherService.getPublicVouchers(
                null,
                true,
                PageRequest.of(0, MAX_SCAN_VOUCHERS),
                customerId,
                branchId
        ).getContent();

        List<ChatMessageResponse.SuggestedVoucher> evaluated = new ArrayList<>();
        for (VoucherResponse voucher : publicVouchers) {
            boolean onlyMinOrderOrEligible = Boolean.TRUE.equals(voucher.canApply())
                    || (voucher.ineligibilityReasons() != null
                    && !voucher.ineligibilityReasons().isEmpty()
                    && voucher.ineligibilityReasons().stream()
                    .allMatch(r -> r == VoucherIneligibilityReason.MIN_ORDER_VALUE));
            if (!onlyMinOrderOrEligible) {
                continue;
            }

            BigDecimal minOrder = voucher.minOrderAmount() == null ? BigDecimal.ZERO : voucher.minOrderAmount();
            boolean canApply = usingHypotheticalAmount
                    ? effectiveTotal.compareTo(minOrder) >= 0
                    : Boolean.TRUE.equals(voucher.canApply());
            BigDecimal amountToMinOrder = canApply
                    ? BigDecimal.ZERO
                    : minOrder.subtract(effectiveTotal).max(BigDecimal.ZERO);

            evaluated.add(new ChatMessageResponse.SuggestedVoucher(
                    voucher.id(),
                    voucher.code(),
                    voucher.title(),
                    voucher.discountType(),
                    voucher.discountValue(),
                    voucher.maxDiscountAmount(),
                    minOrder,
                    voucher.endDate(),
                    canApply,
                    amountToMinOrder,
                    voucher.conditions() == null ? Set.of() : voucher.conditions().applicableCategoryIds()
            ));
        }

        evaluated.sort(Comparator.comparing(ChatMessageResponse.SuggestedVoucher::canApply).reversed()
                .thenComparing(ChatMessageResponse.SuggestedVoucher::amountToMinOrder));
        List<ChatMessageResponse.SuggestedVoucher> topVouchers = evaluated.stream()
                .limit(MAX_VOUCHERS)
                .toList();

        boolean asksFreeship = normalized.contains("freeship") || normalized.contains("free ship");
        String reply = buildVoucherAndFreeshipReply(effectiveTotal, topVouchers, asksFreeship, usingHypotheticalAmount);
        List<String> quickReplies = buildQuickReplies(topVouchers);

        return new ChatTurnResult(
                topVouchers.isEmpty() ? ChatResponseType.TEXT : ChatResponseType.VOUCHER_LIST,
                reply,
                List.of(),
                List.of(),
                null,
                topVouchers,
                List.of(),
                quickReplies
        );
    }

    private static String buildVoucherAndFreeshipReply(
            BigDecimal effectiveTotal,
            List<ChatMessageResponse.SuggestedVoucher> vouchers,
            boolean asksFreeship,
            boolean hypothetical
    ) {
        StringBuilder sb = new StringBuilder();
        if (effectiveTotal.compareTo(BigDecimal.ZERO) > 0) {
            sb.append(hypothetical ? "Với giá trị đơn hàng **" : "Với giỏ hàng hiện tại **")
                    .append(formatVnd(effectiveTotal)).append("**:\n");
        }

        long applicableCount = vouchers.stream().filter(ChatMessageResponse.SuggestedVoucher::canApply).count();
        if (!vouchers.isEmpty()) {
            if (applicableCount > 0) {
                sb.append("- Bạn có **").append(applicableCount)
                        .append(" mã giảm giá** có thể áp dụng ngay.\n");
            }
            vouchers.stream()
                    .filter(v -> !v.canApply() && v.amountToMinOrder().compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .ifPresent(next -> sb.append("- Mua thêm **")
                            .append(formatVnd(next.amountToMinOrder()))
                            .append("** để dùng mã **").append(next.code()).append("**.\n"));
        } else {
            sb.append("- Hiện chưa có mã giảm giá công khai nào khả dụng cho đơn này.\n");
        }

        if (asksFreeship || effectiveTotal.compareTo(BigDecimal.ZERO) > 0) {
            if (effectiveTotal.compareTo(FREESHIP_NEAR_THRESHOLD) < 0) {
                BigDecimal toNear = FREESHIP_NEAR_THRESHOLD.subtract(effectiveTotal);
                sb.append("- **Freeship:** Mua thêm **").append(formatVnd(toNear))
                        .append("** (đạt 300.000đ) để được miễn phí giao hàng trong bán kính ≤ 3 km.");
            } else if (effectiveTotal.compareTo(FREESHIP_WIDE_THRESHOLD) <= 0) {
                BigDecimal toWide = FREESHIP_WIDE_THRESHOLD.subtract(effectiveTotal).add(BigDecimal.ONE);
                sb.append("- **Freeship:** Bạn đã đạt mốc miễn phí giao hàng ≤ 3 km; mua thêm hơn **")
                        .append(formatVnd(FREESHIP_WIDE_THRESHOLD.subtract(effectiveTotal)))
                        .append("** (trên 500.000đ) để được miễn phí giao hàng đến 30 km.");
            } else {
                sb.append("- **Freeship:** Đơn hàng đã đạt mốc miễn phí giao hàng (≤ 30 km).");
            }
        }
        return sb.toString().trim();
    }

    private static List<String> buildQuickReplies(List<ChatMessageResponse.SuggestedVoucher> vouchers) {
        List<String> replies = new ArrayList<>();
        vouchers.stream()
                .filter(v -> !v.canApply() && v.amountToMinOrder().compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .ifPresent(v -> replies.add("Gợi ý sản phẩm thêm " + formatVnd(v.amountToMinOrder()) + " để dùng mã"));
        replies.add("Xem mặt hàng đang giảm giá");
        replies.add("Phí ship tính như thế nào?");
        return replies;
    }

    private static boolean isDiscounted(ProductResponse product) {
        if (product.getDiscountPercent() != null && product.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        return product.getBasePrice() != null
                && product.getDisplayPrice() != null
                && product.getDisplayPrice().compareTo(product.getBasePrice()) < 0;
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
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + "đ";
    }
}
