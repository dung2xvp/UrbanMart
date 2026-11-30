package com.haui.UrbanMart.service;

import com.haui.UrbanMart.config.VnpayConfig;
import com.haui.UrbanMart.config.VnpayProperties;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.Payment;
import com.haui.UrbanMart.entity.PaymentAttemptStatus;
import com.haui.UrbanMart.entity.PaymentMethod;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VnpayService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final VnpayProperties properties;

    private static final DateTimeFormatter VN_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Transactional
    public PaymentInit createPayment(UUID orderId, UUID customerId, String clientIp) {
        if (orderId == null || customerId == null) {
            throw new BadRequestException("Thiếu thông tin thanh toán");
        }

        Order order = orderRepository.findByIdAndCustomer_Id(orderId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        if (order.getPaymentMethod() != PaymentMethod.VNPAY) {
            throw new BadRequestException("Đơn hàng không sử dụng phương thức VNPAY");
        }
        if (order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new BadRequestException("Đơn hàng không ở trạng thái chờ thanh toán");
        }
        if (order.getTotalAmount() == null || order.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Số tiền thanh toán không hợp lệ");
        }
        if (properties.getTmnCode() == null || properties.getTmnCode().isBlank()
                || properties.getHashSecret() == null || properties.getHashSecret().isBlank()) {
            throw new IllegalStateException("Chưa cấu hình VNPAY");
        }

        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
                .plusMinutes(properties.getExpireMinutes());

        Payment payment = paymentRepository.findFirstByOrder_IdAndProviderAndStatusOrderByCreatedAtDesc(
                orderId,
                "VNPAY",
                PaymentAttemptStatus.INITIATED
        ).orElse(null);
        if (payment != null
                && payment.getAmount().compareTo(order.getTotalAmount()) != 0) {
            payment = null;
        }

        String txnRef;
        if (payment != null) {
            txnRef = payment.getProviderReference();
        } else {
            txnRef = ("UM" + order.getOrderCode() + "-" + UUID.randomUUID().toString().replace("-", ""));
            if (txnRef.length() > 100) {
                txnRef = txnRef.substring(0, 100);
            }
            payment = new Payment();
            payment.setOrder(order);
            payment.setProvider("VNPAY");
            payment.setAmount(order.getTotalAmount());
            payment.setCurrency("VND");
            payment.setProviderReference(txnRef);
            payment.setStatus(PaymentAttemptStatus.INITIATED);
            payment = paymentRepository.save(payment);
        }

        order.setPaymentExpiresAt(expiresAt);
        orderRepository.save(order);

        long amountInCents = order.getTotalAmount()
                .movePointRight(2)
                .longValueExact();

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", properties.getVersion());
        params.put("vnp_Command", properties.getCommandPay());
        params.put("vnp_TmnCode", properties.getTmnCode());
        params.put("vnp_Amount", String.valueOf(amountInCents));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan don hang:" + order.getOrderCode());
        params.put("vnp_OrderType", properties.getOrderType());
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", properties.getReturnUrl());
        params.put("vnp_IpAddr", normalizeIp(clientIp));
        params.put("vnp_CreateDate", VN_FORMAT.format(OffsetDateTime.now(
                ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()));
        params.put("vnp_ExpireDate", VN_FORMAT.format(expiresAt.toInstant()));

        String hashData = buildHashData(params);
        String secureHash = VnpayConfig.hmacSHA512(properties.getHashSecret(), hashData);

        String query = buildQuery(params) + "&vnp_SecureHash=" + secureHash;
        return new PaymentInit(
                properties.getPayUrl() + "?" + query,
                txnRef,
                order.getTotalAmount(),
                expiresAt
        );
    }

    @Transactional
    public Map<String, String> handleIpn(Map<String, String> params) {
        String suppliedHash = params.get("vnp_SecureHash");
        Map<String, String> fields = new LinkedHashMap<>(params);
        fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");

        if (suppliedHash == null
                || !MessageDigest.isEqual(
                suppliedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                VnpayConfig.hmacSHA512(properties.getHashSecret(), buildHashData(fields))
                        .getBytes(StandardCharsets.UTF_8))) {
            return ipnResult("97", "Chu ky khong hop le");
        }

        if (!properties.getTmnCode().equals(params.get("vnp_TmnCode"))) {
            return ipnResult("97", "Cau hinh TMN khong hop le");
        }

        String txnRef = params.get("vnp_TxnRef");
        List<Payment> payments = paymentRepository.findAllByProviderAndProviderReference(
                "VNPAY", txnRef == null ? "" : txnRef
        );
        if (payments.isEmpty()) {
            return ipnResult("01", "Khong tim thay giao dich");
        }

        Payment payment = payments.getFirst();
        Order order = payment.getOrder();
        long expectedAmount;
        try {
            expectedAmount = order.getTotalAmount().movePointRight(2).longValueExact();
        } catch (RuntimeException ex) {
            return ipnResult("04", "So tien khong hop le");
        }
        if (!String.valueOf(expectedAmount).equals(params.get("vnp_Amount"))) {
            return ipnResult("04", "So tien khong hop le");
        }

        return processPaymentResult(payment, order, params);
    }

    @Transactional
    protected Map<String, String> processPaymentResult(
            Payment payment,
            Order order,
            Map<String, String> params
    ) {
        if (payment.getStatus() == PaymentAttemptStatus.SUCCEEDED) {
            return ipnResult("00", "Thanh cong");
        }

        String responseCode = params.get("vnp_ResponseCode");
        payment.setRawResponse(new LinkedHashMap<>(params));
        payment.setTransactionId(params.get("vnp_TransactionNo"));

        if ("00".equals(responseCode)) {
            orderRepository.recordSuccessfulVnpayPayment(order.getId());
            payment.setStatus(PaymentAttemptStatus.SUCCEEDED);
            payment.setRefundRequired(order.getStatus()
                    == OrderStatus.CANCELLED);
            paymentRepository.save(payment);
            orderRepository.markPaymentRefundRequiredForCancelledOrder(order.getId());
            return ipnResult("00", "Thanh cong");
        }

        payment.setStatus("24".equals(responseCode)
                ? PaymentAttemptStatus.CANCELLED
                : PaymentAttemptStatus.FAILED);
        paymentRepository.save(payment);
        order.setPaymentStatus(PaymentStatus.FAILED);
        orderRepository.save(order);
        return ipnResult("00", "Thanh cong");
    }

    public PaymentReturn handlePaymentReturn(Map<String, String> params) {
        String suppliedHash = params.get("vnp_SecureHash");
        Map<String, String> fields = new LinkedHashMap<>(params);
        fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");
        boolean validSignature = suppliedHash != null
                && MessageDigest.isEqual(
                suppliedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                VnpayConfig.hmacSHA512(properties.getHashSecret(), buildHashData(fields))
                        .getBytes(StandardCharsets.UTF_8));

        boolean validTmn = properties.getTmnCode() != null
                && properties.getTmnCode().equals(params.get("vnp_TmnCode"));
        return new PaymentReturn(
                validSignature && validTmn,
                "00".equals(params.get("vnp_ResponseCode")),
                params.get("vnp_ResponseCode"),
                params.get("vnp_TxnRef")
        );
    }

    public String buildHashData(Map<String, String> params) {
        List<String> names = new ArrayList<>(params.keySet());
        Collections.sort(names);
        List<String> parts = new ArrayList<>();
        for (String name : names) {
            String value = params.get(name);
            if (value != null && !value.isBlank()) {
                parts.add(name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }
        return String.join("&", parts);
    }

    public String buildQuery(Map<String, String> params) {
        List<String> names = new ArrayList<>(params.keySet());
        Collections.sort(names);
        List<String> parts = new ArrayList<>();
        for (String name : names) {
            String value = params.get(name);
            if (value != null && !value.isBlank()) {
                parts.add(URLEncoder.encode(name, StandardCharsets.UTF_8)
                        + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }
        return String.join("&", parts);
    }

    private String normalizeIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return "127.0.0.1";
        }
        return clientIp.split(",")[0].trim();
    }

    private Map<String, String> ipnResult(String code, String message) {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("RspCode", code);
        result.put("Message", message);
        return result;
    }

    public record PaymentInit(
            String paymentUrl,
            String txnRef,
            BigDecimal amount,
            OffsetDateTime expiresAt
    ) {}

    public record PaymentReturn(
            boolean validSignature,
            boolean succeeded,
            String responseCode,
            String txnRef
    ) {}
}
