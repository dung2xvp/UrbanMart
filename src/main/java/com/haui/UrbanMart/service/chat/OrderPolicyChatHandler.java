package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class OrderPolicyChatHandler implements ChatIntentHandler {

    private static final int MAX_RECENT_ORDERS = 3;
    private static final Pattern ORDER_CODE_PATTERN = Pattern.compile("\\b(UM-\\d{6,}-\\d+)\\b", Pattern.CASE_INSENSITIVE);
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DELIVERY_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final BranchRepository branchRepository;

    @Override
    public Set<ChatIntent> supportedIntents() {
        return Set.of(ChatIntent.ORDER_LOOKUP, ChatIntent.BRANCH_POLICY);
    }

    @Override
    public ChatTurnResult handle(ChatIntentContext context) {
        return switch (context.intent()) {
            case ORDER_LOOKUP -> handleOrderLookup(context);
            case BRANCH_POLICY -> handleBranchPolicy(context);
            default -> throw new IllegalArgumentException("Unsupported intent: " + context.intent());
        };
    }

    private ChatTurnResult handleOrderLookup(ChatIntentContext context) {
        UUID customerId = context.customerId();
        String message = context.request().message();
        Matcher codeMatcher = ORDER_CODE_PATTERN.matcher(message);

        List<Order> orders;
        if (codeMatcher.find()) {
            String orderCode = codeMatcher.group(1);
            Optional<Order> found = orderRepository.findByOrderCodeIgnoreCaseAndCustomer_Id(orderCode, customerId);
            if (found.isEmpty()) {
                return new ChatTurnResult(
                        ChatResponseType.TEXT,
                        "Mình không tìm thấy đơn hàng có mã **" + orderCode.toUpperCase() + "** trong tài khoản của bạn. Bạn kiểm tra lại mã đơn hoặc xem các đơn gần nhất nhé.",
                        List.of(), List.of(), null, List.of(), List.of(),
                        List.of("Đơn hàng gần nhất của mình đang giao tới đâu rồi?", "Chính sách đổi trả như thế nào?")
                );
            }
            orders = List.of(found.get());
        } else {
            orders = orderRepository.findAllByCustomer_IdOrderByCreatedAtDesc(
                    customerId,
                    PageRequest.of(0, MAX_RECENT_ORDERS)
            ).getContent();
        }

        if (orders.isEmpty()) {
            return new ChatTurnResult(
                    ChatResponseType.TEXT,
                    "Bạn hiện chưa có đơn hàng nào trên UrbanMart. Bạn cần mình gợi ý sản phẩm hoặc món ăn hôm nay không?",
                    List.of(), List.of(), null, List.of(), List.of(),
                    List.of("Xem mặt hàng đang giảm giá", "Cho mình xin các mã giảm giá đang áp dụng")
            );
        }

        List<ChatMessageResponse.SuggestedOrder> suggestedOrders = orders.stream()
                .map(order -> new ChatMessageResponse.SuggestedOrder(
                        order.getId(),
                        order.getOrderCode(),
                        order.getStatus().name(),
                        statusLabel(order.getStatus()),
                        order.getTotalAmount(),
                        orderItemRepository.countByOrder_Id(order.getId()),
                        formatDeliveryTime(order.getEstimatedDeliveryTime()),
                        order.getCreatedAt()
                ))
                .toList();

        ChatMessageResponse.SuggestedOrder latest = suggestedOrders.get(0);
        String reply = suggestedOrders.size() == 1
                ? "Đơn hàng **" + latest.orderCode() + "** của bạn hiện đang ở trạng thái **" + latest.statusLabel() + "**."
                : "Dưới đây là **" + suggestedOrders.size() + " đơn hàng gần nhất** của bạn (mới nhất là **"
                + latest.orderCode() + "** — **" + latest.statusLabel() + "**):";

        return new ChatTurnResult(
                ChatResponseType.ORDER_STATUS,
                reply,
                List.of(),
                List.of(),
                null,
                List.of(),
                suggestedOrders,
                List.of("Hàng giao bị dập nát thì đổi trả ra sao?", "Chi nhánh mở cửa đến mấy giờ?")
        );
    }

    private ChatTurnResult handleBranchPolicy(ChatIntentContext context) {
        Branch branch = branchRepository.findById(context.request().branchId()).orElse(null);

        StringBuilder sb = new StringBuilder();
        if (branch != null) {
            sb.append("**Thông tin chi nhánh ").append(branch.getName()).append(":**\n");
            sb.append("- **Địa chỉ:** ").append(branch.getAddress()).append('\n');
            if (branch.getPhone() != null && !branch.getPhone().isBlank()) {
                sb.append("- **Hotline:** ").append(branch.getPhone()).append('\n');
            }
            sb.append("- **Giờ mở cửa:** ").append(formatOpeningHours(branch.getOpeningHours())).append('\n');
            sb.append("- **Phạm vi giao hàng:** tối đa ")
                    .append(branch.getDeliveryRadiusKm() == null ? "40" : branch.getDeliveryRadiusKm().stripTrailingZeros().toPlainString())
                    .append(" km.\n\n");
        }

        sb.append("**Biểu phí giao hàng tiêu chuẩn:**\n")
                .append("- Đơn dưới **300.000đ**: 10.000đ (≤ 3 km), 20.000đ (≤ 10 km), 30.000đ (≤ 20 km), 40.000đ (≤ 40 km).\n")
                .append("- Đơn từ **300.000đ – 500.000đ**: **Miễn phí** (≤ 3 km), 10.000đ (≤ 10 km), 15.000đ (≤ 20 km), 20.000đ (≤ 40 km).\n")
                .append("- Đơn trên **500.000đ**: **Miễn phí** (≤ 30 km), 20.000đ (30 – 40 km).\n\n")
                .append("**Chính sách đổi trả & hoàn tiền:**\n")
                .append("- Nếu hàng giao bị dập nát, hư hỏng hoặc thiếu/sai sản phẩm, bạn gửi yêu cầu đổi trả ngay trong chi tiết đơn hàng trong vòng **72 giờ** kể từ khi nhận hàng (trước khi đơn tự động hoàn tất) để chi nhánh và quản trị viên kiểm tra, hoàn tiền.");

        return new ChatTurnResult(
                ChatResponseType.BRANCH_POLICY,
                sb.toString(),
                List.of(),
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("Đơn hàng gần nhất của mình đang giao tới đâu rồi?", "Mua thêm bao nhiêu nữa thì được freeship?")
        );
    }

    static String statusLabel(OrderStatus status) {
        if (status == null) {
            return "Không xác định";
        }
        return switch (status) {
            case PENDING -> "Chờ xác nhận";
            case PROCESSING -> "Đang chuẩn bị hàng";
            case SHIPPING -> "Đang giao hàng";
            case READY_FOR_PICKUP -> "Sẵn sàng nhận tại cửa hàng";
            case DELIVERY_FAILED -> "Giao hàng thất bại";
            case DELIVERED_PENDING_CONFIRMATION -> "Đã giao - Chờ xác nhận";
            case RETURNED -> "Đã hoàn trả";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    private static String formatDeliveryTime(OffsetDateTime time) {
        if (time == null) {
            return null;
        }
        return time.atZoneSameInstant(VIETNAM_ZONE).format(DELIVERY_FORMATTER);
    }

    private static String formatOpeningHours(Map<String, String> openingHours) {
        if (openingHours == null || openingHours.isEmpty()) {
            return "Chưa cập nhật trên hệ thống";
        }
        StringBuilder sb = new StringBuilder();
        openingHours.forEach((day, hours) -> {
            if (!sb.isEmpty()) {
                sb.append("; ");
            }
            sb.append(day).append(": ").append(hours);
        });
        return sb.toString();
    }
}
