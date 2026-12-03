package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.CompleteOrderReturnRefundRequest;
import com.haui.UrbanMart.dto.request.CreateOrderReturnRequest;
import com.haui.UrbanMart.dto.request.OrderReturnDecisionRequest;
import com.haui.UrbanMart.dto.request.OrderReturnRejectionRequest;
import com.haui.UrbanMart.dto.request.ReceiveOrderReturnRequest;
import com.haui.UrbanMart.dto.response.OrderReturnResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderItem;
import com.haui.UrbanMart.entity.OrderReturn;
import com.haui.UrbanMart.entity.OrderReturnItem;
import com.haui.UrbanMart.entity.OrderReturnStatus;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.Payment;
import com.haui.UrbanMart.entity.PaymentAttemptStatus;
import com.haui.UrbanMart.entity.PaymentMethod;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.OrderReturnItemRepository;
import com.haui.UrbanMart.repository.OrderReturnRepository;
import com.haui.UrbanMart.repository.PaymentRepository;
import com.haui.UrbanMart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderReturnService {

    private static final int RETURN_WINDOW_DAYS = 7;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderReturnRepository orderReturnRepository;
    private final OrderReturnItemRepository orderReturnItemRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final InventoryService inventoryService;
    private final VnpayService vnpayService;

    @Transactional
    public OrderReturnResponse create(
            UUID customerId,
            UUID orderId,
            CreateOrderReturnRequest request
    ) {
        Order order = orderRepository.findForReturnByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        validateReturnWindow(order);

        Map<UUID, OrderItem> orderItems = orderItemRepository
                .findAllByOrder_IdOrderByProduct_IdAsc(orderId).stream()
                .collect(Collectors.toMap(OrderItem::getId, Function.identity()));
        List<OrderReturnItem> previousItems =
                orderReturnItemRepository.findAllByOrderReturn_Order_Id(orderId);
        Map<UUID, Long> committedQuantities = committedQuantities(previousItems);

        Set<UUID> seenOrderItemIds = new HashSet<>();
        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setReason(request.reason().trim());

        for (var requested : request.items()) {
            if (!seenOrderItemIds.add(requested.orderItemId())) {
                throw new BadRequestException(
                        "Mỗi sản phẩm chỉ được xuất hiện một lần trong yêu cầu"
                );
            }
            OrderItem orderItem = orderItems.get(requested.orderItemId());
            if (orderItem == null) {
                throw new BadRequestException(
                        "Sản phẩm không thuộc đơn hàng đang được yêu cầu trả"
                );
            }
            long alreadyCommitted = committedQuantities.getOrDefault(orderItem.getId(), 0L);
            if (alreadyCommitted != 0
                    || requested.quantity() != orderItem.getQuantity()) {
                throw new BadRequestException(
                        "Yêu cầu trả phải bao gồm toàn bộ số lượng đã mua của sản phẩm"
                );
            }

            OrderReturnItem returnItem = new OrderReturnItem();
            returnItem.setOrderReturn(orderReturn);
            returnItem.setOrderItem(orderItem);
            returnItem.setRequestedQuantity(requested.quantity());
            orderReturn.getItems().add(returnItem);
        }

        orderReturnRepository.save(orderReturn);
        return toResponse(orderReturn);
    }

    @Transactional(readOnly = true)
    public List<OrderReturnResponse> getCustomerReturns(UUID customerId, UUID orderId) {
        if (orderRepository.findByIdAndCustomer_Id(orderId, customerId).isEmpty()) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng");
        }
        return orderReturnRepository
                .findAllByCustomer_IdAndOrder_IdOrderByCreatedAtDesc(customerId, orderId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderReturnResponse> getAdminReturns(
            OrderReturnStatus status,
            Pageable pageable
    ) {
        Page<OrderReturnResponse> page = orderReturnRepository.findAllForAdmin(status, pageable)
                .map(this::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public OrderReturnResponse getAdminReturn(UUID returnId) {
        return toResponse(findReturn(returnId));
    }

    @Transactional
    public OrderReturnResponse approve(
            UUID returnId,
            UUID adminId,
            OrderReturnDecisionRequest decision
    ) {
        OrderReturn orderReturn = findReturnForUpdate(returnId);
        requireStatus(orderReturn, OrderReturnStatus.REQUESTED);
        for (OrderReturnItem item : orderReturn.getItems()) {
            item.setApprovedQuantity(item.getRequestedQuantity());
        }
        orderReturn.setStatus(OrderReturnStatus.APPROVED);
        orderReturn.setAdminNote(normalizeNote(decision.note()));
        orderReturn.setReviewedBy(findUser(adminId));
        orderReturn.setReviewedAt(OffsetDateTime.now());
        return toResponse(orderReturn);
    }

    @Transactional
    public OrderReturnResponse reject(
            UUID returnId,
            UUID adminId,
            OrderReturnRejectionRequest decision
    ) {
        OrderReturn orderReturn = findReturnForUpdate(returnId);
        requireStatus(orderReturn, OrderReturnStatus.REQUESTED);
        orderReturn.setStatus(OrderReturnStatus.REJECTED);
        orderReturn.setAdminNote(decision.note().trim());
        orderReturn.setReviewedBy(findUser(adminId));
        orderReturn.setReviewedAt(OffsetDateTime.now());
        return toResponse(orderReturn);
    }

    @Transactional
    public OrderReturnResponse receive(
            UUID returnId,
            UUID adminId,
            ReceiveOrderReturnRequest receipt
    ) {
        OrderReturn orderReturn = findReturnForUpdate(returnId);
        requireStatus(orderReturn, OrderReturnStatus.APPROVED);

        Map<UUID, OrderReturnItem> itemsById = orderReturn.getItems().stream()
                .collect(Collectors.toMap(OrderReturnItem::getId, Function.identity()));
        if (receipt.items().size() != itemsById.size()) {
            throw new BadRequestException(
                    "Phải ghi nhận tình trạng của tất cả sản phẩm đã duyệt"
            );
        }

        Set<UUID> seenIds = new HashSet<>();
        Map<OrderReturnItem, Integer> sellableQuantities = new HashMap<>();
        long totalReceived = 0L;
        for (var receivedItem : receipt.items()) {
            if (!seenIds.add(receivedItem.returnItemId())) {
                throw new BadRequestException("Dòng sản phẩm bị lặp trong biên bản nhận hàng");
            }
            OrderReturnItem item = itemsById.get(receivedItem.returnItemId());
            if (item == null) {
                throw new BadRequestException(
                        "Dòng sản phẩm không thuộc yêu cầu trả hàng này"
                );
            }
            if (receivedItem.receivedQuantity() != item.getApprovedQuantity()) {
                throw new BadRequestException(
                        "Phải nhận đúng toàn bộ số lượng đã duyệt, không được thiếu hoặc thừa"
                );
            }
            if (receivedItem.sellableQuantity() > receivedItem.receivedQuantity()) {
                throw new BadRequestException(
                        "Số lượng nhập lại không được vượt quá số lượng thực nhận"
                );
            }
            if (receivedItem.sellableQuantity() > 0
                    && item.getOrderItem().getProduct() == null) {
                throw new BadRequestException(
                        "Sản phẩm không còn trong danh mục nên không thể nhập lại kho"
                );
            }
            sellableQuantities.put(item, receivedItem.sellableQuantity());
            item.setReceivedQuantity(receivedItem.receivedQuantity());
            totalReceived += receivedItem.receivedQuantity();
        }
        if (totalReceived == 0) {
            throw new BadRequestException("Phải ghi nhận ít nhất một sản phẩm đã nhận");
        }

        calculateRefund(orderReturn);
        User admin = findUser(adminId);
        for (var entry : sellableQuantities.entrySet()) {
            OrderReturnItem item = entry.getKey();
            int quantity = entry.getValue();
            item.setSellableQuantity(quantity);
            if (quantity > 0) {
                inventoryService.receiveReturn(
                        orderReturn.getOrder().getBranch().getId(),
                        item.getOrderItem().getProduct().getId(),
                        quantity,
                        orderReturn.getOrder().getId(),
                        adminId,
                        "Nhập lại từ yêu cầu trả hàng " + returnId
                );
            }
        }
        orderReturn.setStatus(OrderReturnStatus.REFUND_PENDING);
        orderReturn.setAdminNote(normalizeNote(receipt.note()));
        orderReturn.setReceivedAt(OffsetDateTime.now());
        orderReturnRepository.save(orderReturn);
        return toResponse(orderReturn);
    }

    @Transactional
    public OrderReturnResponse completeRefund(
            UUID returnId,
            UUID adminId,
            CompleteOrderReturnRefundRequest request
    ) {
        OrderReturn orderReturn = findReturnForUpdate(returnId);
        if (orderReturn.getStatus() == OrderReturnStatus.REFUNDED) {
            return toResponse(orderReturn);
        }
        requireStatus(orderReturn, OrderReturnStatus.REFUND_PENDING);

        User admin = findUser(adminId);
        if (orderReturn.getOrder().getPaymentMethod() == PaymentMethod.VNPAY) {
            if (orderReturn.getRefundRequestId() != null
                    && !orderReturn.getRefundRequestId().isBlank()) {
                throw new ConflictException(
                        "Yêu cầu hoàn trước chưa có kết quả xác thực; hãy đối soát với VNPAY "
                                + "trước khi gửi yêu cầu mới"
                );
            }
            Payment payment = paymentRepository
                    .findFirstByOrder_IdAndProviderAndStatusOrderByCreatedAtDesc(
                            orderReturn.getOrder().getId(),
                            "VNPAY",
                            PaymentAttemptStatus.SUCCEEDED
                    )
                    .orElseThrow(() -> new ConflictException(
                            "Không tìm thấy giao dịch VNPAY đã thanh toán để hoàn tiền"
                    ));
            BigDecimal alreadyRefunded = orderReturnRepository
                    .findAllByOrder_IdAndStatus(
                            orderReturn.getOrder().getId(),
                            OrderReturnStatus.REFUNDED
                    )
                    .stream()
                    .map(OrderReturn::getRefundAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (alreadyRefunded.add(orderReturn.getRefundAmount())
                    .compareTo(payment.getAmount()) > 0) {
                throw new ConflictException(
                        "Tổng tiền hoàn vượt quá số tiền đã thanh toán qua VNPAY"
                );
            }
            VnpayService.RefundResult result = vnpayService.refund(
                    payment,
                    orderReturn,
                    admin.getFullName()
            );
            orderReturn.setRefundRequestId(result.requestId());
            if (!result.succeeded()) {
                orderReturn.setAdminNote(
                        "VNPAY chưa xác nhận hoàn tiền. Mã yêu cầu: "
                                + result.requestId() + "; mã phản hồi: "
                                + result.responseCode() + "; " + result.message()
                );
                return toResponse(orderReturn);
            }
            orderReturn.setRefundReference(
                    result.transactionNo() == null || result.transactionNo().isBlank()
                            ? result.requestId()
                            : result.transactionNo()
            );
        } else {
            if (request == null || request.refundReference() == null
                    || request.refundReference().trim().isEmpty()) {
                throw new BadRequestException(
                        "COD cần mã đối soát sau khi ADMIN hoàn tiền thủ công"
                );
            }
            orderReturn.setRefundReference(request.refundReference().trim());
        }

        orderReturn.setStatus(OrderReturnStatus.REFUNDED);
        orderReturn.setRefundedBy(admin);
        orderReturn.setRefundedAt(OffsetDateTime.now());
        updateOrderWhenFullyReturned(orderReturn);
        return toResponse(orderReturn);
    }

    private void validateReturnWindow(Order order) {
        if ((order.getStatus() != OrderStatus.DELIVERED_PENDING_CONFIRMATION
                && order.getStatus() != OrderStatus.COMPLETED)
                || order.getDeliveredAt() == null) {
            throw new ConflictException(
                    "Chỉ đơn đã giao thành công mới có thể yêu cầu trả hàng"
            );
        }
        if (order.getDeliveredAt().plusDays(RETURN_WINDOW_DAYS).isBefore(OffsetDateTime.now())) {
            throw new ConflictException("Đã quá thời hạn 7 ngày để yêu cầu trả hàng");
        }
    }

    private Map<UUID, Long> committedQuantities(List<OrderReturnItem> previousItems) {
        Map<UUID, Long> committed = new HashMap<>();
        for (OrderReturnItem item : previousItems) {
            long quantity = switch (item.getOrderReturn().getStatus()) {
                case REQUESTED -> item.getRequestedQuantity();
                case APPROVED -> item.getApprovedQuantity();
                case REFUND_PENDING, REFUNDED -> item.getReceivedQuantity();
                case REJECTED -> 0;
            };
            committed.merge(item.getOrderItem().getId(), quantity, Long::sum);
        }
        return committed;
    }

    private void calculateRefund(OrderReturn orderReturn) {
        BigDecimal returnedGross = BigDecimal.ZERO;
        for (OrderReturnItem item : orderReturn.getItems()) {
            BigDecimal gross = item.getOrderItem().getTotalPrice()
                    .multiply(BigDecimal.valueOf(item.getReceivedQuantity()))
                    .divide(
                            BigDecimal.valueOf(item.getOrderItem().getQuantity()),
                            2,
                            RoundingMode.HALF_UP
                    );
            item.setRefundAmount(gross);
            returnedGross = returnedGross.add(gross);
        }

        BigDecimal subtotal = orderReturn.getOrder().getSubtotal();
        BigDecimal discount = BigDecimal.ZERO;
        if (subtotal.signum() > 0 && returnedGross.signum() > 0) {
            discount = orderReturn.getOrder().getDiscountAmount()
                    .multiply(returnedGross)
                    .divide(subtotal, 2, RoundingMode.HALF_UP);
        }
        BigDecimal allocatedDiscount = BigDecimal.ZERO;
        BigDecimal refundTotal = BigDecimal.ZERO;
        List<OrderReturnItem> items = orderReturn.getItems();
        int lastRefundableItemIndex = -1;
        for (int index = 0; index < items.size(); index++) {
            if (items.get(index).getRefundAmount().signum() > 0) {
                lastRefundableItemIndex = index;
            }
        }
        for (int index = 0; index < items.size(); index++) {
            OrderReturnItem item = items.get(index);
            BigDecimal gross = item.getRefundAmount();
            BigDecimal lineDiscount = BigDecimal.ZERO;
            if (gross.signum() > 0) {
                lineDiscount = index == lastRefundableItemIndex
                        ? discount.subtract(allocatedDiscount)
                        : discount.multiply(gross)
                                .divide(returnedGross, 2, RoundingMode.DOWN);
            }
            allocatedDiscount = allocatedDiscount.add(lineDiscount);
            BigDecimal lineRefund = gross.subtract(lineDiscount).max(BigDecimal.ZERO);
            item.setRefundAmount(lineRefund);
            refundTotal = refundTotal.add(lineRefund);
        }
        orderReturn.setRefundAmount(refundTotal);
    }

    private void updateOrderWhenFullyReturned(OrderReturn orderReturn) {
        Order order = orderReturn.getOrder();
        List<OrderItem> purchasedItems =
                orderItemRepository.findAllByOrder_IdOrderByProduct_IdAsc(order.getId());
        Map<UUID, Long> refundedQuantities = new HashMap<>();
        BigDecimal totalRefunded = BigDecimal.ZERO;
        for (OrderReturnItem item :
                orderReturnItemRepository.findAllByOrderReturn_Order_Id(order.getId())) {
            if (item.getOrderReturn().getStatus() == OrderReturnStatus.REFUNDED) {
                refundedQuantities.merge(
                        item.getOrderItem().getId(),
                        (long) item.getReceivedQuantity(),
                        Long::sum
                );
                totalRefunded = totalRefunded.add(item.getRefundAmount());
            }
        }

        boolean fullyReturned = purchasedItems.stream().allMatch(item ->
                refundedQuantities.getOrDefault(item.getId(), 0L) >= item.getQuantity());
        if (fullyReturned) {
            order.setStatus(OrderStatus.RETURNED);
            order.setReturnedAt(OffsetDateTime.now());
        }
        if (totalRefunded.compareTo(order.getTotalAmount()) >= 0) {
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }
    }

    private OrderReturnResponse toResponse(OrderReturn orderReturn) {
        if (orderReturn.getItems().isEmpty()) {
            orderReturn.setItems(
                    orderReturnItemRepository.findAllByOrderReturn_IdOrderByIdAsc(
                            orderReturn.getId()
                    )
            );
        }
        return OrderReturnResponse.from(orderReturn);
    }

    private OrderReturn findReturn(UUID returnId) {
        return orderReturnRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy yêu cầu trả hàng"
                ));
    }

    private OrderReturn findReturnForUpdate(UUID returnId) {
        return orderReturnRepository.findForUpdateById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy yêu cầu trả hàng"
                ));
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy tài khoản xử lý yêu cầu"
                ));
    }

    private void requireStatus(OrderReturn orderReturn, OrderReturnStatus status) {
        if (orderReturn.getStatus() != status) {
            throw new ConflictException(
                    "Yêu cầu trả hàng không còn ở trạng thái " + status
            );
        }
    }

    private String normalizeNote(String note) {
        return note == null || note.trim().isEmpty() ? null : note.trim();
    }
}
