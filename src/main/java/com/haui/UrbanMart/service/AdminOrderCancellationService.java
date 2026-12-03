package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.CustomerCancellationMonitorResponse;
import com.haui.UrbanMart.dto.response.OrderCancellationHistoryResponse;
import com.haui.UrbanMart.dto.response.OrderCancellationMonitorResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.OrderActor;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminOrderCancellationService {

    private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final OrderRepository orderRepository;
    private final int warningThreshold;

    public AdminOrderCancellationService(
            OrderRepository orderRepository,
            @Value("${urbanmart.orders.cancellation-warning-threshold:3}")
            int warningThreshold
    ) {
        if (warningThreshold < 1) {
            throw new IllegalArgumentException(
                    "Ngưỡng cảnh báo hủy đơn phải lớn hơn hoặc bằng 1"
            );
        }
        this.orderRepository = orderRepository;
        this.warningThreshold = warningThreshold;
    }

    @Transactional(readOnly = true)
    public OrderCancellationMonitorResponse getCancellationMonitor(
            YearMonth requestedMonth,
            Pageable pageable
    ) {
        YearMonth month = requestedMonth == null
                ? YearMonth.from(LocalDate.now(BUSINESS_TIME_ZONE))
                : requestedMonth;
        OffsetDateTime start = month.atDay(1)
                .atStartOfDay(BUSINESS_TIME_ZONE)
                .toOffsetDateTime();
        OffsetDateTime end = month.plusMonths(1)
                .atDay(1)
                .atStartOfDay(BUSINESS_TIME_ZONE)
                .toOffsetDateTime();

        Page<OrderRepository.CustomerCancellationSummary> summaries =
                orderRepository.findCustomerCancellationWarnings(
                        start, end, warningThreshold, pageable
                );
        List<UUID> customerIds = summaries.getContent().stream()
                .map(OrderRepository.CustomerCancellationSummary::getCustomerId)
                .toList();
        Map<UUID, List<OrderCancellationHistoryResponse>> cancellationsByCustomer =
                getCancellationHistory(customerIds, start, end);

        Page<CustomerCancellationMonitorResponse> customers = summaries.map(summary ->
                new CustomerCancellationMonitorResponse(
                        summary.getCustomerId(),
                        summary.getCustomerName(),
                        summary.getCustomerPhone(),
                        summary.getCancellationCount(),
                        summary.getCodCancellationCount(),
                        cancellationsByCustomer.getOrDefault(
                                summary.getCustomerId(), List.of()
                        )
                )
        );

        return new OrderCancellationMonitorResponse(
                month.toString(),
                warningThreshold,
                PageResponse.from(customers)
        );
    }

    private Map<UUID, List<OrderCancellationHistoryResponse>> getCancellationHistory(
            List<UUID> customerIds,
            OffsetDateTime start,
            OffsetDateTime end
    ) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }

        Map<UUID, List<OrderCancellationHistoryResponse>> history = new HashMap<>();
        orderRepository
                .findAllByCustomer_IdInAndStatusAndCancelledByAndCancelledAtGreaterThanEqualAndCancelledAtLessThanOrderByCancelledAtDesc(
                        customerIds,
                        OrderStatus.CANCELLED,
                        OrderActor.CUSTOMER,
                        start,
                        end
                )
                .forEach(order -> history.computeIfAbsent(
                        order.getCustomer().getId(),
                        ignored -> new ArrayList<>()
                ).add(new OrderCancellationHistoryResponse(
                        order.getId(),
                        order.getOrderCode(),
                        order.getPaymentMethod(),
                        order.getTotalAmount(),
                        order.getCancelReason(),
                        order.getCancelledAt()
                )));
        return history;
    }
}
