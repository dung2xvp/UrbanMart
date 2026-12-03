package com.haui.UrbanMart.service;

import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderActor;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.PaymentMethod;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminOrderCancellationServiceTest {

    @Test
    void returnsFlaggedCustomersAndTheirCancellationHistoryForSelectedMonth() {
        UUID customerId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderRepository.CustomerCancellationSummary summary =
                cancellationSummary(customerId);
        var pageable = PageRequest.of(0, 20);
        when(orderRepository.findCustomerCancellationWarnings(
                any(), any(), eq(3), eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(summary), pageable, 1));

        Order order = new Order();
        order.setId(orderId);
        order.setCustomer(user(customerId));
        order.setOrderCode("UM-1001");
        order.setPaymentMethod(PaymentMethod.COD);
        order.setTotalAmount(new BigDecimal("125000.00"));
        order.setCancelReason("Khách đổi ý");
        order.setCancelledAt(OffsetDateTime.parse("2026-12-02T10:00:00+07:00"));
        when(orderRepository
                .findAllByCustomer_IdInAndStatusAndCancelledByAndCancelledAtGreaterThanEqualAndCancelledAtLessThanOrderByCancelledAtDesc(
                        List.of(customerId),
                        OrderStatus.CANCELLED,
                        OrderActor.CUSTOMER,
                        OffsetDateTime.parse("2026-12-01T00:00:00+07:00"),
                        OffsetDateTime.parse("2027-01-01T00:00:00+07:00")
                ))
                .thenReturn(List.of(order));

        var response = new AdminOrderCancellationService(orderRepository, 3)
                .getCancellationMonitor(YearMonth.of(2026, 12), pageable);

        assertEquals("2026-12", response.month());
        assertEquals(3, response.warningThreshold());
        assertEquals(1, response.flaggedCustomers().totalElements());
        var flaggedCustomer = response.flaggedCustomers().content().getFirst();
        assertEquals(customerId, flaggedCustomer.customerId());
        assertEquals(3, flaggedCustomer.cancellationCount());
        assertEquals(2, flaggedCustomer.codCancellationCount());
        assertEquals(orderId, flaggedCustomer.cancellations().getFirst().orderId());
        assertEquals("Khách đổi ý", flaggedCustomer.cancellations().getFirst().reason());

        verify(orderRepository).findCustomerCancellationWarnings(
                OffsetDateTime.parse("2026-12-01T00:00:00+07:00"),
                OffsetDateTime.parse("2027-01-01T00:00:00+07:00"),
                3,
                pageable
        );
    }

    private OrderRepository.CustomerCancellationSummary cancellationSummary(UUID customerId) {
        return new OrderRepository.CustomerCancellationSummary() {
            @Override
            public UUID getCustomerId() {
                return customerId;
            }

            @Override
            public String getCustomerName() {
                return "Nguyen Van A";
            }

            @Override
            public String getCustomerPhone() {
                return "0900000000";
            }

            @Override
            public Long getCancellationCount() {
                return 3L;
            }

            @Override
            public Long getCodCancellationCount() {
                return 2L;
            }
        };
    }

    private User user(UUID customerId) {
        var user = new User();
        user.setId(customerId);
        return user;
    }
}
