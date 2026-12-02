package com.haui.UrbanMart.service;

import com.haui.UrbanMart.config.VnpayConfig;
import com.haui.UrbanMart.config.VnpayProperties;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderReturn;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.Payment;
import com.haui.UrbanMart.entity.PaymentAttemptStatus;
import com.haui.UrbanMart.entity.PaymentMethod;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VnpayServiceTest {

    private OrderRepository orderRepository;
    private PaymentRepository paymentRepository;
    private VnpayProperties properties;
    private VnpayApiClient vnpayApiClient;
    private VnpayService service;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        properties = new VnpayProperties();
        properties.setTmnCode("TESTTMNCODE");
        properties.setHashSecret("TESTHASHSECRET");
        properties.setPayUrl("https://sandbox.example/payment");
        properties.setReturnUrl("http://localhost/api/vnpay/return");
        properties.setApiUrl("https://sandbox.vnpayment.vn/merchant_webapi/api/transaction");
        properties.setApiIpAddr("203.0.113.10");
        properties.setVersion("2.1.0");
        properties.setCommandPay("pay");
        properties.setOrderType("other");
        properties.setExpireMinutes(15);
        vnpayApiClient = mock(VnpayApiClient.class);
        service = new VnpayService(
                orderRepository,
                paymentRepository,
                properties,
                vnpayApiClient
        );
    }

    @Test
    void createsPaymentFromOrderInsteadOfClientAmount() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Order order = vnpayOrder(orderId);
        when(orderRepository.findByIdAndCustomer_Id(orderId, customerId))
                .thenReturn(Optional.of(order));
        when(paymentRepository.findFirstByOrder_IdAndProviderAndStatusOrderByCreatedAtDesc(
                orderId, "VNPAY", PaymentAttemptStatus.INITIATED))
                .thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VnpayService.PaymentInit result =
                service.createPayment(orderId, customerId, "203.0.113.10");

        assertTrue(result.paymentUrl().startsWith("https://sandbox.example/payment?"));
        assertTrue(result.paymentUrl().contains("vnp_Amount=10000000"));
        assertTrue(result.paymentUrl().contains("vnp_TmnCode=TESTTMNCODE"));
        assertTrue(result.paymentUrl().contains("vnp_SecureHash="));
        assertEquals(new BigDecimal("100000"), result.amount());
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void rejectsNonVnpayOrderAndNonPositiveAmount() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Order order = vnpayOrder(orderId);
        order.setPaymentMethod(PaymentMethod.COD);
        when(orderRepository.findByIdAndCustomer_Id(orderId, customerId))
                .thenReturn(Optional.of(order));

        assertThrows(
                BadRequestException.class,
                () -> service.createPayment(orderId, customerId, "127.0.0.1")
        );

        order.setPaymentMethod(PaymentMethod.VNPAY);
        order.setTotalAmount(BigDecimal.ZERO);
        assertThrows(
                BadRequestException.class,
                () -> service.createPayment(orderId, customerId, "127.0.0.1")
        );
    }

    @Test
    void rejectsInvalidIpnSignature() {
        Map<String, String> params = signedParams("10000000", "00", "UMORDER001");
        params.put("vnp_SecureHash", "000000");

        Map<String, String> result = service.handleIpn(params);

        assertEquals("97", result.get("RspCode"));
        verify(paymentRepository, never()).findAllByProviderAndProviderReference(any(), any());
    }

    @Test
    void processesSuccessfulIpnOnceAndIsIdempotent() {
        Order order = vnpayOrder(UUID.randomUUID());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProvider("VNPAY");
        payment.setAmount(order.getTotalAmount());
        payment.setProviderReference("UMORDER001");
        payment.setStatus(PaymentAttemptStatus.INITIATED);

        Map<String, String> params = signedParams("10000000", "00", "UMORDER001");
        params.put("vnp_TransactionNo", "VNP-123");
        when(paymentRepository.findAllByProviderAndProviderReference("VNPAY", "UMORDER001"))
                .thenReturn(List.of(payment));
        when(orderRepository.recordSuccessfulVnpayPayment(order.getId()))
                .thenAnswer(invocation -> {
                    order.setPaymentStatus(PaymentStatus.PAID);
                    return 1;
                });

        Map<String, String> first = service.handleIpn(params);
        assertEquals("00", first.get("RspCode"));
        assertEquals(PaymentAttemptStatus.SUCCEEDED, payment.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());

        Map<String, String> second = service.handleIpn(params);
        assertEquals("00", second.get("RspCode"));
        verify(paymentRepository).save(payment);
    }

    @Test
    void successfulIpnForCancelledOrderCreatesRefundRequirement() {
        Order order = vnpayOrder(UUID.randomUUID());
        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProvider("VNPAY");
        payment.setAmount(order.getTotalAmount());
        payment.setProviderReference("UMORDER001-LATE");
        payment.setStatus(PaymentAttemptStatus.INITIATED);
        when(paymentRepository.findAllByProviderAndProviderReference(
                "VNPAY", "UMORDER001-LATE"
        )).thenReturn(List.of(payment));
        when(orderRepository.recordSuccessfulVnpayPayment(order.getId()))
                .thenAnswer(invocation -> {
                    order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
                    order.setRefundRequired(true);
                    return 1;
                });

        Map<String, String> result = service.handleIpn(
                signedParams("10000000", "00", "UMORDER001-LATE")
        );

        assertEquals("00", result.get("RspCode"));
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, order.getPaymentStatus());
        assertTrue(order.isRefundRequired());
        assertTrue(payment.isRefundRequired());
        assertEquals(PaymentAttemptStatus.SUCCEEDED, payment.getStatus());
        verify(orderRepository).markPaymentRefundRequiredForCancelledOrder(order.getId());
    }

    @Test
    void rejectsIpnAmountDifferentFromOrder() {
        Order order = vnpayOrder(UUID.randomUUID());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProviderReference("UMORDER002");
        payment.setStatus(PaymentAttemptStatus.INITIATED);

        Map<String, String> params = signedParams("999", "00", "UMORDER002");
        when(paymentRepository.findAllByProviderAndProviderReference("VNPAY", "UMORDER002"))
                .thenReturn(List.of(payment));

        Map<String, String> result = service.handleIpn(params);

        assertEquals("04", result.get("RspCode"));
        assertFalse(PaymentAttemptStatus.SUCCEEDED == payment.getStatus());
    }

    @Test
    void cancellationMarksPaymentCancelled() {
        Order order = vnpayOrder(UUID.randomUUID());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProviderReference("UMORDER003");
        payment.setStatus(PaymentAttemptStatus.INITIATED);

        Map<String, String> params = signedParams("10000000", "24", "UMORDER003");
        when(paymentRepository.findAllByProviderAndProviderReference("VNPAY", "UMORDER003"))
                .thenReturn(List.of(payment));

        Map<String, String> result = service.handleIpn(params);

        assertEquals("00", result.get("RspCode"));
        assertEquals(PaymentAttemptStatus.CANCELLED, payment.getStatus());
        assertEquals(PaymentStatus.FAILED, order.getPaymentStatus());
    }

    @Test
    void returnRequiresValidSignatureButDoesNotConfirmOrder() {
        Map<String, String> params = signedParams("10000000", "00", "UMORDER004");

        VnpayService.PaymentReturn result = service.handlePaymentReturn(params);

        assertTrue(result.validSignature());
        assertTrue(result.succeeded());

        params.put("vnp_SecureHash", "invalid");
        VnpayService.PaymentReturn invalid = service.handlePaymentReturn(params);
        assertFalse(invalid.validSignature());
    }

    @Test
    void submitsSignedPartialRefundAndVerifiesVnpayResponse() {
        UUID returnId = UUID.randomUUID();
        Order order = vnpayOrder(UUID.randomUUID());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setProviderReference("UM-REF-001");
        payment.setTransactionId("123456789");
        payment.setTransactionDate("20261201123045");
        payment.setCreatedAt(OffsetDateTime.now());
        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(returnId);
        orderReturn.setOrder(order);
        orderReturn.setRefundAmount(new BigDecimal("25000"));

        when(vnpayApiClient.postTransaction(
                any(),
                org.mockito.ArgumentMatchers.anyMap()
        )).thenAnswer(invocation -> {
            Map<String, String> request = invocation.getArgument(1);
            assertEquals("refund", request.get("vnp_Command"));
            assertEquals("03", request.get("vnp_TransactionType"));
            assertEquals("2500000", request.get("vnp_Amount"));
            assertEquals("UM-REF-001", request.get("vnp_TxnRef"));
            assertEquals("123456789", request.get("vnp_TransactionNo"));
            assertEquals("20261201123045", request.get("vnp_TransactionDate"));
            assertEquals(
                    VnpayConfig.hmacSHA512(
                            properties.getHashSecret(),
                            requestHashData(request)
                    ),
                    request.get("vnp_SecureHash")
            );
            return signedRefundResponse(request);
        });

        VnpayService.RefundResult result = service.refund(payment, orderReturn, "Admin User");

        assertTrue(result.succeeded());
        assertEquals("00", result.responseCode());
        assertEquals("00", result.transactionStatus());
        assertEquals(32, result.requestId().length());
        assertEquals(result.requestId(), orderReturn.getRefundRequestId());
    }

    @Test
    void rejectsRefundResponseWithInvalidSignature() {
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("100000"));
        payment.setProviderReference("UM-REF-002");
        payment.setTransactionId("123456789");
        payment.setTransactionDate("20261201123045");
        OrderReturn orderReturn = new OrderReturn();
        orderReturn.setId(UUID.randomUUID());
        orderReturn.setOrder(vnpayOrder(UUID.randomUUID()));
        orderReturn.setRefundAmount(new BigDecimal("100000"));

        when(vnpayApiClient.postTransaction(any(), org.mockito.ArgumentMatchers.anyMap()))
                .thenReturn(Map.of(
                        "vnp_ResponseCode", "00",
                        "vnp_TransactionStatus", "00",
                        "vnp_SecureHash", "bad"
                ));

        VnpayService.RefundResult result =
                service.refund(payment, orderReturn, "Admin User");
        assertFalse(result.succeeded());
        assertEquals("INVALID_RESPONSE", result.responseCode());
    }

    private Map<String, Object> signedRefundResponse(Map<String, String> request) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("vnp_ResponseId", "RESP-123");
        response.put("vnp_Command", "refund");
        response.put("vnp_ResponseCode", "00");
        response.put("vnp_Message", "Success");
        response.put("vnp_TmnCode", properties.getTmnCode());
        response.put("vnp_TxnRef", request.get("vnp_TxnRef"));
        response.put("vnp_Amount", request.get("vnp_Amount"));
        response.put("vnp_BankCode", "NCB");
        response.put("vnp_PayDate", "20261202102030");
        response.put("vnp_TransactionNo", "REFUND-123");
        response.put("vnp_TransactionType", request.get("vnp_TransactionType"));
        response.put("vnp_TransactionStatus", "00");
        response.put("vnp_OrderInfo", request.get("vnp_OrderInfo"));
        String[] fields = {
                "vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message",
                "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate",
                "vnp_TransactionNo", "vnp_TransactionType", "vnp_TransactionStatus",
                "vnp_OrderInfo", "vnp_PromotionCode", "vnp_PromotionAmount"
        };
        String data = java.util.Arrays.stream(fields)
                .map(field -> {
                    Object value = response.get(field);
                    return value == null ? "" : value.toString();
                })
                .collect(java.util.stream.Collectors.joining("|"));
        response.put(
                "vnp_SecureHash",
                VnpayConfig.hmacSHA512(properties.getHashSecret(), data)
        );
        return response;
    }

    private String requestHashData(Map<String, String> request) {
        String[] fields = {
                "vnp_RequestId", "vnp_Version", "vnp_Command", "vnp_TmnCode",
                "vnp_TransactionType", "vnp_TxnRef", "vnp_Amount", "vnp_TransactionNo",
                "vnp_TransactionDate", "vnp_CreateBy", "vnp_CreateDate", "vnp_IpAddr",
                "vnp_OrderInfo"
        };
        return java.util.Arrays.stream(fields)
                .map(request::get)
                .collect(java.util.stream.Collectors.joining("|"));
    }

    private Order vnpayOrder(UUID orderId) {
        Order order = new Order();
        order.setId(orderId);
        order.setOrderCode("UM" + orderId.toString().substring(0, 8).toUpperCase());
        order.setPaymentMethod(PaymentMethod.VNPAY);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setTotalAmount(new BigDecimal("100000"));
        return order;
    }

    private Map<String, String> signedParams(
            String amount,
            String responseCode,
            String txnRef
    ) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_TmnCode", "TESTTMNCODE");
        params.put("vnp_Amount", amount);
        params.put("vnp_ResponseCode", responseCode);
        params.put("vnp_TransactionNo", "VNP-123");
        params.put("vnp_TxnRef", txnRef);
        String hash = VnpayConfig.hmacSHA512(
                properties.getHashSecret(),
                service.buildHashData(params)
        );
        params.put("vnp_SecureHash", hash);
        return params;
    }
}
