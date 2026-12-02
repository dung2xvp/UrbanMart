package com.haui.UrbanMart.service;

import com.haui.UrbanMart.config.VnpayConfig;
import com.haui.UrbanMart.config.VnpayProperties;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.Payment;
import com.haui.UrbanMart.entity.PaymentAttemptStatus;
import com.haui.UrbanMart.entity.PaymentMethod;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.entity.OrderReturn;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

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
    private final VnpayApiClient vnpayApiClient;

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
        payment.setTransactionDate(params.get("vnp_CreateDate"));
        paymentRepository.save(payment);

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

    public RefundResult refund(
            Payment payment,
            OrderReturn orderReturn,
            String adminName
    ) {
        requireConfigured(properties.getApiUrl(), "Chưa cấu hình VNPAY API URL");
        requireConfigured(properties.getApiIpAddr(), "Chưa cấu hình IP máy chủ gọi API VNPAY");
        requireConfigured(properties.getHashSecret(), "Chưa cấu hình VNPAY hash secret");
        requireConfigured(properties.getTmnCode(), "Chưa cấu hình VNPAY terminal code");
        if (payment.getTransactionId() == null || payment.getTransactionId().isBlank()
                || payment.getTransactionDate() == null
                || payment.getTransactionDate().isBlank()) {
            throw new BadRequestException(
                    "Thiếu mã hoặc thời gian giao dịch VNPAY gốc để hoàn tiền"
            );
        }
        if (adminName == null || adminName.isBlank()) {
            throw new BadRequestException("Thiếu thông tin ADMIN khởi tạo hoàn tiền");
        }

        BigDecimal amount = orderReturn.getRefundAmount();
        if (amount == null || amount.signum() <= 0
                || amount.compareTo(payment.getAmount()) > 0) {
            throw new BadRequestException("Số tiền hoàn VNPAY không hợp lệ");
        }
        String requestId = orderReturn.getRefundRequestId();
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString().replace("-", "");
            orderReturn.setRefundRequestId(requestId);
        }

        String transactionType = amount.compareTo(payment.getAmount()) == 0 ? "02" : "03";
        long amountInCents = amount.movePointRight(2).longValueExact();
        String createDate = VN_FORMAT.format(OffsetDateTime.now(
                ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_RequestId", requestId);
        params.put("vnp_Version", properties.getVersion());
        params.put("vnp_Command", "refund");
        params.put("vnp_TmnCode", properties.getTmnCode());
        params.put("vnp_TransactionType", transactionType);
        params.put("vnp_TxnRef", payment.getProviderReference());
        params.put("vnp_Amount", String.valueOf(amountInCents));
        params.put("vnp_OrderInfo", "Hoan tien don hang " + orderReturn.getOrder().getOrderCode());
        params.put("vnp_TransactionNo", payment.getTransactionId());
        params.put("vnp_TransactionDate", payment.getTransactionDate());
        params.put("vnp_CreateBy", adminName.trim());
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_IpAddr", properties.getApiIpAddr());

        String hashData = refundRequestHashData(params);
        params.put("vnp_SecureHash", VnpayConfig.hmacSHA512(
                properties.getHashSecret(),
                hashData
        ));
        if (params.get("vnp_SecureHash").isBlank()) {
            throw new IllegalStateException("Không thể tạo chữ ký yêu cầu hoàn tiền VNPAY");
        }

        Map<String, Object> response;
        try {
            response = vnpayApiClient.postTransaction(properties.getApiUrl(), params);
        } catch (RestClientException ex) {
            return new RefundResult(
                    false,
                    requestId,
                    "TRANSPORT_ERROR",
                    "Không nhận được phản hồi xác thực từ VNPAY; cần đối soát trước khi thử lại",
                    null,
                    transactionType,
                    null
            );
        }

        if (!verifyRefundResponse(response)
                || !"refund".equals(responseValue(response, "vnp_Command"))
                || !properties.getTmnCode().equals(responseValue(response, "vnp_TmnCode"))
                || !payment.getProviderReference().equals(
                        responseValue(response, "vnp_TxnRef"))
                || !String.valueOf(amountInCents).equals(
                        responseValue(response, "vnp_Amount"))
                || !transactionType.equals(
                        responseValue(response, "vnp_TransactionType"))) {
            return new RefundResult(
                    false,
                    requestId,
                    "INVALID_RESPONSE",
                    "Phản hồi hoàn tiền VNPAY không hợp lệ; cần đối soát giao dịch",
                    null,
                    transactionType,
                    null
            );
        }

        String responseCode = responseValue(response, "vnp_ResponseCode");
        String transactionStatus = responseValue(response, "vnp_TransactionStatus");
        boolean succeeded = "00".equals(responseCode) && "00".equals(transactionStatus);
        return new RefundResult(
                succeeded,
                requestId,
                responseCode,
                responseValue(response, "vnp_Message"),
                responseValue(response, "vnp_TransactionNo"),
                transactionType,
                transactionStatus
        );
    }

    private boolean verifyRefundResponse(Map<String, Object> response) {
        String suppliedHash = responseValue(response, "vnp_SecureHash");
        if (suppliedHash.isBlank()) {
            return false;
        }
        String[] fields = {
                "vnp_ResponseId",
                "vnp_Command",
                "vnp_ResponseCode",
                "vnp_Message",
                "vnp_TmnCode",
                "vnp_TxnRef",
                "vnp_Amount",
                "vnp_BankCode",
                "vnp_PayDate",
                "vnp_TransactionNo",
                "vnp_TransactionType",
                "vnp_TransactionStatus",
                "vnp_OrderInfo",
                "vnp_PromotionCode",
                "vnp_PromotionAmount"
        };
        String data = String.join("|", java.util.Arrays.stream(fields)
                .map(field -> responseValue(response, field))
                .toList());
        String expectedHash = VnpayConfig.hmacSHA512(properties.getHashSecret(), data);
        return !expectedHash.isBlank() && MessageDigest.isEqual(
                suppliedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String refundRequestHashData(Map<String, String> params) {
        String[] fields = {
                "vnp_RequestId",
                "vnp_Version",
                "vnp_Command",
                "vnp_TmnCode",
                "vnp_TransactionType",
                "vnp_TxnRef",
                "vnp_Amount",
                "vnp_TransactionNo",
                "vnp_TransactionDate",
                "vnp_CreateBy",
                "vnp_CreateDate",
                "vnp_IpAddr",
                "vnp_OrderInfo"
        };
        return String.join("|", java.util.Arrays.stream(fields)
                .map(params::get)
                .toList());
    }

    private String responseValue(Map<String, Object> response, String name) {
        Object value = response.get(name);
        return value == null ? "" : value.toString();
    }

    private void requireConfigured(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(message);
        }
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

    public record RefundResult(
            boolean succeeded,
            String requestId,
            String responseCode,
            String message,
            String transactionNo,
            String transactionType,
            String transactionStatus
    ) {}
}
