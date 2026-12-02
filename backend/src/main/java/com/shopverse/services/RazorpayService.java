package com.shopverse.services;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.shopverse.entities.Order;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;

@Service
public class RazorpayService {
    private final String keyId;
    private final String secret;
    private final RestClient client;

    @Autowired
    public RazorpayService(@Value("${razorpay.key-id}") String keyId,
                           @Value("${razorpay.key-secret}") String secret) {
        this(keyId, secret, RestClient.builder().requestFactory(requestFactory()));
    }

    RazorpayService(String keyId, String secret, RestClient.Builder builder) {
        this.keyId = keyId;
        this.secret = secret;
        this.client = builder.baseUrl("https://api.razorpay.com/v1")
                .defaultHeaders(headers -> headers.setBasicAuth(keyId, secret))
                .build();
    }

    private static SimpleClientHttpRequestFactory requestFactory() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(10_000);
        return requestFactory;
    }

    public boolean isEnabled() {
        return keyId.startsWith("rzp_test_") && !secret.isBlank();
    }

    public void requireEnabled() {
        if (!isEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay test checkout is disabled.");
        }
    }

    public Map<String, String> createOrder(Order order) {
        requireEnabled();
        long amount = amountInPaise(order);
        try {
            GatewayOrder gatewayOrder = client.post().uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amount, "currency", "INR", "receipt", order.getId().toString()))
                    .retrieve().body(GatewayOrder.class);
            if (gatewayOrder == null || gatewayOrder.id() == null || !gatewayOrder.id().startsWith("order_")) {
                throw new RestClientException("Missing Razorpay order ID");
            }
            order.getPayment().setRazorpayOrderId(gatewayOrder.id());
            return Map.of("key", keyId, "order_id", gatewayOrder.id(), "amount", Long.toString(amount), "currency", "INR");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not start Razorpay checkout. Please try again.", e);
        }
    }

    public void verifySignature(Order order, String paymentId, String signature) {
        requireEnabled();
        String gatewayOrderId = order.getPayment().getRazorpayOrderId();
        if (gatewayOrderId == null || paymentId == null || !paymentId.matches("pay_[A-Za-z0-9]+")
                || !matchesSignature(gatewayOrderId, paymentId, signature, secret)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Razorpay payment confirmation.");
        }
    }

    public void verifyCapturedPayment(Order order, String paymentId) {
        GatewayPayment payment;
        try {
            payment = client.get().uri("/payments/{id}", paymentId).retrieve().body(GatewayPayment.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay verification is unavailable. Please retry verification.", e);
        }
        if (payment == null || !Objects.equals(payment.id(), paymentId)
                || !Objects.equals(payment.order_id(), order.getPayment().getRazorpayOrderId())
                || payment.amount() != amountInPaise(order) || !"INR".equals(payment.currency())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Razorpay payment does not match this order.");
        }
        if (!"captured".equals(payment.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment has not been captured yet. Please retry verification.");
        }
    }

    static boolean matchesSignature(String orderId, String paymentId, String signature, String secret) {
        if (signature == null || !signature.matches("[a-fA-F0-9]{64}")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(expected, HexFormat.of().parseHex(signature));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not verify Razorpay signature", e);
        }
    }

    private static long amountInPaise(Order order) {
        return order.getTotalAmount().movePointRight(2).longValueExact();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GatewayOrder(String id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GatewayPayment(String id, String order_id, long amount, String currency, String status) {}
}
