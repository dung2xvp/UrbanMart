package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.CompleteOrderReturnRefundRequest;
import com.haui.UrbanMart.dto.request.CreateOrderReturnItemRequest;
import com.haui.UrbanMart.dto.request.CreateOrderReturnRequest;
import com.haui.UrbanMart.dto.request.ReceiveOrderReturnItemRequest;
import com.haui.UrbanMart.dto.request.ReceiveOrderReturnRequest;
import com.haui.UrbanMart.entity.Branch;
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
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.OrderReturnItemRepository;
import com.haui.UrbanMart.repository.OrderReturnRepository;
import com.haui.UrbanMart.repository.PaymentRepository;
import com.haui.UrbanMart.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderReturnServiceTest {

    @Test
    void createsReturnRequestForDeliveredOrderWithinSevenDays() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        OrderItem orderItem = orderItem(orderId, 2, "100.00");
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(orderRepository.findForReturnByIdAndCustomerId(orderId, customerId))
                .thenReturn(Optional.of(order));
        when(orderItemRepository.findAllByOrder_IdOrderByProduct_IdAsc(orderId))
                .thenReturn(List.of(orderItem));
        when(returnItemRepository.findAllByOrderReturn_Order_Id(orderId))
                .thenReturn(List.of());
        when(returnRepository.save(any(OrderReturn.class))).thenAnswer(invocation -> {
            OrderReturn saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var result = service(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository
        ).create(
                customerId,
                orderId,
                new CreateOrderReturnRequest(
                        "Damaged package",
                        List.of(new CreateOrderReturnItemRequest(orderItem.getId(), 2))
                )
        );

        assertEquals(OrderReturnStatus.REQUESTED, result.status());
        assertEquals(2, result.items().getFirst().requestedQuantity());
    }

    @Test
    void rejectsQuantityNotEqualToPurchased() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        OrderItem orderItem = orderItem(orderId, 1, "100.00");
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(orderRepository.findForReturnByIdAndCustomerId(orderId, customerId))
                .thenReturn(Optional.of(order(orderId, customerId, OrderStatus.COMPLETED)));
        when(orderItemRepository.findAllByOrder_IdOrderByProduct_IdAsc(orderId))
                .thenReturn(List.of(orderItem));
        when(returnItemRepository.findAllByOrderReturn_Order_Id(orderId))
                .thenReturn(List.of());

        assertThrows(
                BadRequestException.class,
                () -> service(
                        orderRepository,
                        orderItemRepository,
                        returnRepository,
                        returnItemRepository,
                        paymentRepository,
                        userRepository
                ).create(
                        customerId,
                        orderId,
                        new CreateOrderReturnRequest(
                                "Return",
                                List.of(new CreateOrderReturnItemRequest(orderItem.getId(), 2))
                        )
                )
        );
    }

    @Test
    void rejectsPartialReturnRequest() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        OrderItem orderItem = orderItem(orderId, 2, "100.00");
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(orderRepository.findForReturnByIdAndCustomerId(orderId, customerId))
                .thenReturn(Optional.of(order(orderId, customerId, OrderStatus.COMPLETED)));
        when(orderItemRepository.findAllByOrder_IdOrderByProduct_IdAsc(orderId))
                .thenReturn(List.of(orderItem));
        when(returnItemRepository.findAllByOrderReturn_Order_Id(orderId))
                .thenReturn(List.of());

        assertThrows(
                BadRequestException.class,
                () -> service(
                        orderRepository,
                        orderItemRepository,
                        returnRepository,
                        returnItemRepository,
                        paymentRepository,
                        userRepository
                ).create(
                        customerId,
                        orderId,
                        new CreateOrderReturnRequest(
                                "Return",
                                List.of(new CreateOrderReturnItemRequest(orderItem.getId(), 1))
                        )
                )
        );
    }

    @Test
    void calculatesDiscountedRefundAndRecordsReturnAfterManualRefund() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID returnId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setSubtotal(new BigDecimal("100.00"));
        order.setDiscountAmount(new BigDecimal("10.00"));
        order.setShippingFee(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("90.00"));

        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setStatus(OrderReturnStatus.APPROVED);
        orderReturn.setReason("Damaged package");

        OrderItem orderItem = orderItem(orderId, 1, "100.00");
        OrderReturnItem returnItem = new OrderReturnItem();
        returnItem.setId(UUID.randomUUID());
        returnItem.setOrderReturn(orderReturn);
        returnItem.setOrderItem(orderItem);
        returnItem.setRequestedQuantity(1);
        returnItem.setApprovedQuantity(1);
        orderReturn.setItems(List.of(returnItem));

        User admin = new User();
        admin.setId(adminId);
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(returnRepository.findForUpdateById(returnId)).thenReturn(Optional.of(orderReturn));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(orderItemRepository.findAllByOrder_IdOrderByProduct_IdAsc(orderId))
                .thenReturn(List.of(orderItem));
        when(returnItemRepository.findAllByOrderReturn_Order_Id(orderId))
                .thenReturn(List.of(returnItem));

        OrderReturnService service = service(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository
        );

        var received = service.receive(
                returnId,
                adminId,
                new ReceiveOrderReturnRequest(
                        null,
                        List.of(new ReceiveOrderReturnItemRequest(returnItem.getId(), 1, 0))
                )
        );

        assertEquals(OrderReturnStatus.REFUND_PENDING, received.status());
        assertEquals(new BigDecimal("90.00"), received.refundAmount());
        verify(returnRepository).save(orderReturn);

        var refunded = service.completeRefund(
                returnId,
                adminId,
                new CompleteOrderReturnRefundRequest(" BANK-RETURN-001 ")
        );

        assertEquals(OrderReturnStatus.REFUNDED, refunded.status());
        assertEquals("BANK-RETURN-001", refunded.refundReference());
        assertEquals(OrderStatus.RETURNED, order.getStatus());
        assertEquals(PaymentStatus.REFUNDED, order.getPaymentStatus());
        verify(userRepository, times(2)).findById(adminId);
    }

    @Test
    void rejectsReceiptOfFewerThanTheApprovedQuantity() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID returnId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setSubtotal(new BigDecimal("100.00"));
        order.setDiscountAmount(new BigDecimal("10.00"));
        order.setTotalAmount(new BigDecimal("90.00"));
        Branch branch = new Branch();
        branch.setId(branchId);
        order.setBranch(branch);

        Product product = new Product();
        product.setId(productId);
        OrderItem orderItem = orderItem(orderId, 2, "100.00");
        orderItem.setProduct(product);
        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setStatus(OrderReturnStatus.APPROVED);
        OrderReturnItem returnItem = new OrderReturnItem();
        returnItem.setId(UUID.randomUUID());
        returnItem.setOrderReturn(orderReturn);
        returnItem.setOrderItem(orderItem);
        returnItem.setRequestedQuantity(2);
        returnItem.setApprovedQuantity(2);
        orderReturn.setItems(List.of(returnItem));

        User admin = new User();
        admin.setId(adminId);
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InventoryService inventoryService = mock(InventoryService.class);
        when(returnRepository.findForUpdateById(returnId)).thenReturn(Optional.of(orderReturn));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        OrderReturnService service = new OrderReturnService(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository,
                inventoryService,
                mock(VnpayService.class)
        );
        assertThrows(
                BadRequestException.class,
                () -> service.receive(
                        returnId,
                        adminId,
                        new ReceiveOrderReturnRequest(
                                null,
                                List.of(new ReceiveOrderReturnItemRequest(
                                        returnItem.getId(),
                                        1,
                                        1
                                ))
                        )
                )
        );
    }

    @Test
    void receivesExactlyTheApprovedQuantity() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID returnId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setSubtotal(new BigDecimal("100.00"));
        order.setDiscountAmount(new BigDecimal("10.00"));
        order.setTotalAmount(new BigDecimal("90.00"));
        Branch branch = new Branch();
        branch.setId(branchId);
        order.setBranch(branch);

        Product product = new Product();
        product.setId(productId);
        OrderItem orderItem = orderItem(orderId, 2, "100.00");
        orderItem.setProduct(product);
        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setStatus(OrderReturnStatus.APPROVED);
        OrderReturnItem returnItem = new OrderReturnItem();
        returnItem.setId(UUID.randomUUID());
        returnItem.setOrderReturn(orderReturn);
        returnItem.setOrderItem(orderItem);
        returnItem.setRequestedQuantity(2);
        returnItem.setApprovedQuantity(2);
        orderReturn.setItems(List.of(returnItem));

        User admin = new User();
        admin.setId(adminId);
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InventoryService inventoryService = mock(InventoryService.class);
        when(returnRepository.findForUpdateById(returnId)).thenReturn(Optional.of(orderReturn));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        var result = new OrderReturnService(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository,
                inventoryService,
                mock(VnpayService.class)
        ).receive(
                returnId,
                adminId,
                new ReceiveOrderReturnRequest(
                        null,
                        List.of(new ReceiveOrderReturnItemRequest(returnItem.getId(), 2, 1))
                )
        );

        assertEquals(new BigDecimal("90.00"), result.refundAmount());
        assertEquals(2, result.items().getFirst().receivedQuantity());
        assertEquals(1, result.items().getFirst().sellableQuantity());
        verify(inventoryService).receiveReturn(
                branchId,
                productId,
                1,
                orderId,
                adminId,
                "Nhập lại từ yêu cầu trả hàng " + returnId
        );
    }

    @Test
    void automaticallyCallsVnpayAndMarksRefundOnlyAfterSuccess() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID returnId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setPaymentMethod(PaymentMethod.VNPAY);
        order.setTotalAmount(new BigDecimal("90.00"));
        order.setSubtotal(new BigDecimal("100.00"));
        order.setDiscountAmount(new BigDecimal("10.00"));

        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setStatus(OrderReturnStatus.REFUND_PENDING);
        orderReturn.setRefundAmount(new BigDecimal("90.00"));
        orderReturn.setItems(List.of());

        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("90.00"));
        payment.setProviderReference("UM-RETURN-001");
        payment.setStatus(PaymentAttemptStatus.SUCCEEDED);
        User admin = new User();
        admin.setId(adminId);
        admin.setFullName("Admin User");

        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InventoryService inventoryService = mock(InventoryService.class);
        VnpayService vnpayService = mock(VnpayService.class);

        when(returnRepository.findForUpdateById(returnId)).thenReturn(Optional.of(orderReturn));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(paymentRepository.findFirstByOrder_IdAndProviderAndStatusOrderByCreatedAtDesc(
                orderId,
                "VNPAY",
                PaymentAttemptStatus.SUCCEEDED
        )).thenReturn(Optional.of(payment));
        when(vnpayService.refund(payment, orderReturn, "Admin User"))
                .thenReturn(new VnpayService.RefundResult(
                        true,
                        "RETURNREQUESTID00000000000000000",
                        "00",
                        "Success",
                        "REFUND-123",
                        "02",
                        "00"
                ));

        var result = new OrderReturnService(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository,
                inventoryService,
                vnpayService
        ).completeRefund(returnId, adminId, null);

        assertEquals(OrderReturnStatus.REFUNDED, result.status());
        assertEquals("REFUND-123", result.refundReference());
        verify(vnpayService).refund(payment, orderReturn, "Admin User");
    }

    @Test
    void doesNotResendRefundWhenVnpayOutcomeIsUncertain() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID returnId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setPaymentMethod(PaymentMethod.VNPAY);

        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setCustomer(order.getCustomer());
        orderReturn.setStatus(OrderReturnStatus.REFUND_PENDING);
        orderReturn.setRefundAmount(new BigDecimal("90.00"));

        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("100.00"));
        payment.setProviderReference("UM-RETURN-002");
        User admin = new User();
        admin.setId(adminId);
        admin.setFullName("Admin User");

        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        VnpayService vnpayService = mock(VnpayService.class);

        when(returnRepository.findForUpdateById(returnId)).thenReturn(Optional.of(orderReturn));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(paymentRepository.findFirstByOrder_IdAndProviderAndStatusOrderByCreatedAtDesc(
                orderId,
                "VNPAY",
                PaymentAttemptStatus.SUCCEEDED
        )).thenReturn(Optional.of(payment));
        when(vnpayService.refund(payment, orderReturn, "Admin User"))
                .thenReturn(new VnpayService.RefundResult(
                        false,
                        "REQUEST-UNCERTAIN",
                        "TRANSPORT_ERROR",
                        "Timeout",
                        null,
                        "03",
                        null
                ));
        OrderReturnService service = new OrderReturnService(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository,
                mock(InventoryService.class),
                vnpayService
        );

        var result = service.completeRefund(returnId, adminId, null);
        assertEquals(OrderReturnStatus.REFUND_PENDING, result.status());
        assertEquals("REQUEST-UNCERTAIN", result.refundRequestId());

        assertThrows(
                ConflictException.class,
                () -> service.completeRefund(returnId, adminId, null)
        );
        verify(vnpayService).refund(payment, orderReturn, "Admin User");
    }

    @Test
    void refusesReturnRequestAfterSevenDayWindow() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Order order = order(orderId, customerId, OrderStatus.COMPLETED);
        order.setDeliveredAt(OffsetDateTime.now().minusDays(8));
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        OrderReturnRepository returnRepository = mock(OrderReturnRepository.class);
        OrderReturnItemRepository returnItemRepository =
                mock(OrderReturnItemRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(orderRepository.findForReturnByIdAndCustomerId(orderId, customerId))
                .thenReturn(Optional.of(order));

        assertThrows(
                ConflictException.class,
                () -> service(
                        orderRepository,
                        orderItemRepository,
                        returnRepository,
                        returnItemRepository,
                        paymentRepository,
                        userRepository
                ).create(
                        customerId,
                        orderId,
                        new CreateOrderReturnRequest(
                                "Return",
                                List.of(new CreateOrderReturnItemRequest(
                                        UUID.randomUUID(),
                                        1
                                ))
                        )
                )
        );
    }

    private OrderReturnService service(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderReturnRepository returnRepository,
            OrderReturnItemRepository returnItemRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository
    ) {
        return new OrderReturnService(
                orderRepository,
                orderItemRepository,
                returnRepository,
                returnItemRepository,
                paymentRepository,
                userRepository,
                mock(InventoryService.class),
                mock(VnpayService.class)
        );
    }

    private Order order(UUID id, UUID customerId, OrderStatus status) {
        User customer = new User();
        customer.setId(customerId);
        customer.setFullName("Test Customer");

        Order order = new Order();
        order.setId(id);
        order.setOrderCode("UM-RETURN-001");
        order.setCustomer(customer);
        order.setStatus(status);
        order.setDeliveredAt(OffsetDateTime.now().minusDays(1));
        order.setSubtotal(new BigDecimal("100.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("100.00"));
        order.setPaymentStatus(PaymentStatus.PAID);
        return order;
    }

    private OrderItem orderItem(UUID orderId, int quantity, String totalPrice) {
        Order order = new Order();
        order.setId(orderId);
        OrderItem item = new OrderItem();
        item.setId(UUID.randomUUID());
        item.setOrder(order);
        item.setProductName("Test product");
        item.setSku("TEST-001");
        item.setUnit("each");
        item.setQuantity(quantity);
        item.setUnitPrice(new BigDecimal(totalPrice)
                .divide(BigDecimal.valueOf(quantity), 2));
        item.setTotalPrice(new BigDecimal(totalPrice));
        return item;
    }
}
