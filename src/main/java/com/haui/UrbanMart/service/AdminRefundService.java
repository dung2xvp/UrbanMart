package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.CompleteRefundRequest;
import com.haui.UrbanMart.dto.response.OrderRefundResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminRefundService {

    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public PageResponse<OrderRefundResponse> getPendingRefunds(Pageable pageable) {
        return PageResponse.from(orderRepository
                .findAllByStatusAndPaymentStatusAndRefundRequiredTrueOrderByCancelledAtAsc(
                        OrderStatus.CANCELLED,
                        PaymentStatus.REFUND_PENDING,
                        pageable
                )
                .map(OrderRefundResponse::from));
    }

    @Transactional
    public OrderRefundResponse completeRefund(
            UUID orderId,
            UUID adminId,
            CompleteRefundRequest request
    ) {
        if (orderId == null || adminId == null || request == null
                || request.refundReference() == null
                || request.refundReference().trim().isEmpty()) {
            throw new BadRequestException("Thông tin xác nhận hoàn tiền không hợp lệ");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        String refundReference = request.refundReference().trim();

        if (order.getPaymentStatus() == PaymentStatus.REFUNDED
                && refundReference.equals(order.getRefundReference())) {
            return OrderRefundResponse.from(order);
        }

        if (orderRepository.completeRefund(orderId, adminId, refundReference) == 0) {
            throw new ConflictException(
                    "Đơn hàng không còn ở trạng thái chờ hoàn tiền"
            );
        }
        if (orderRepository.clearPaymentRefundRequired(orderId) == 0) {
            throw new ConflictException(
                    "Không tìm thấy giao dịch đã thanh toán để đối chiếu hoàn tiền"
            );
        }

        Order refundedOrder = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        return OrderRefundResponse.from(refundedOrder);
    }
}
