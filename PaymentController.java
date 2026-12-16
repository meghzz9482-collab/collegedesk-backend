package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.domain.FeePayment;
import com.collegedesk.repository.FeePaymentRepository;
import com.collegedesk.security.CurrentUser;
import com.collegedesk.service.AuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Online fee payment. app.payments.mode = off | demo | razorpay.
 *  - demo: simulated checkout, for presentations only (never enable on a public server).
 *  - razorpay: creates a real Razorpay order and verifies the payment signature server-side.
 * The amount always comes from the database, never from the browser.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final FeePaymentRepository fees;
    private final CurrentUser me;
    private final AuditService audit;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${app.payments.mode:off}") private String mode;
    @Value("${app.payments.razorpay-key-id:}") private String keyId;
    @Value("${app.payments.razorpay-key-secret:}") private String keySecret;

    public record OrderRequest(Long feeId) {}
    public record VerifyRequest(Long feeId, String orderId, String paymentId, String signature) {}

    private FeePayment ownFee(Long feeId) {
        Long sid = me.studentId();
        FeePayment f = feeId == null ? null : fees.findById(feeId).orElse(null);
        if (f == null || sid == null || f.getStudent() == null || !sid.equals(f.getStudent().getId()))
            throw ApiException.notFound("Fee record not found");
        return f;
    }

    @GetMapping("/config")
    public ApiResponse<Map<String, Object>> config() {
        return ApiResponse.ok(Map.of("mode", mode));
    }

    @PostMapping("/create-order")
    public ApiResponse<Map<String, Object>> createOrder(@RequestBody OrderRequest req) {
        if ("off".equals(mode)) throw ApiException.badRequest("Online payment is not enabled");
        FeePayment fee = ownFee(req.feeId());
        if ("PAID".equalsIgnoreCase(fee.getStatus())) throw ApiException.badRequest("This fee is already paid");
        if (fee.getAmount() == null || fee.getAmount().signum() <= 0) throw ApiException.badRequest("Invalid fee amount");
        long paise = fee.getAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();

        String orderId = "demo".equals(mode) ? "demo_order_" + UUID.randomUUID() : createRazorpayOrder(paise, "fee_" + fee.getId());
        fee.setGatewayOrderId(orderId);
        fees.save(fee);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mode", mode);
        out.put("orderId", orderId);
        out.put("amount", paise);
        out.put("currency", "INR");
        out.put("key", "razorpay".equals(mode) ? keyId : "");
        return ApiResponse.ok(out);
    }

    @PostMapping("/verify")
    public ApiResponse<FeePayment> verify(@RequestBody VerifyRequest req) {
        FeePayment fee = ownFee(req.feeId());
        if ("PAID".equalsIgnoreCase(fee.getStatus())) return ApiResponse.ok("Already paid", fee);
        if (req.orderId() == null || !req.orderId().equals(fee.getGatewayOrderId())) throw ApiException.badRequest("Order does not match this fee");

        boolean ok;
        if ("demo".equals(mode)) ok = req.orderId().startsWith("demo_order_");
        else if ("razorpay".equals(mode) && req.paymentId() != null && req.signature() != null)
            ok = MessageDigest.isEqual(hmacHex(req.orderId() + "|" + req.paymentId(), keySecret).getBytes(StandardCharsets.UTF_8),
                    req.signature().getBytes(StandardCharsets.UTF_8));
        else ok = false;
        if (!ok) {
            audit.log("PAYMENT_VERIFY_FAILED", "FeePayment", fee.getId(), null);
            throw ApiException.badRequest("Payment verification failed");
        }
        fee.setStatus("PAID");
        fee.setPaymentDate(LocalDate.now());
        fee.setReference(req.paymentId() == null ? req.orderId() : req.paymentId());
        FeePayment saved = fees.save(fee);
        audit.log("FEE_PAID", "FeePayment", fee.getId(), "ref " + saved.getReference());
        return ApiResponse.ok("Payment successful", saved);
    }

    private String createRazorpayOrder(long paise, String receipt) {
        if (keyId.isBlank() || keySecret.isBlank()) throw ApiException.badRequest("Payment gateway is not configured");
        try {
            String body = mapper.writeValueAsString(Map.of("amount", paise, "currency", "INR", "receipt", receipt));
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest r = HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/orders"))
                    .header("Authorization", "Basic " + auth).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> resp = http.send(r, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) {
                log.warn("Razorpay order failed with HTTP {}", resp.statusCode());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment gateway error");
            }
            return mapper.readTree(resp.body()).get("id").asText();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment gateway unreachable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment gateway interrupted");
        }
    }

    private static String hmacHex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC failure", e);
        }
    }
}
