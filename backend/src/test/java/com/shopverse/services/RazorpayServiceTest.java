package com.shopverse.services;

import com.shopverse.entities.Order;
import com.shopverse.entities.Payment;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RazorpayServiceTest {
    private final RestClient.Builder transport = RestClient.builder();
    private final MockRestServiceServer gateway = MockRestServiceServer.bindTo(transport).build();
    private final RazorpayService razorpay = new RazorpayService("rzp_test_shopverse", "test-secret", transport);
    private final Order order = Order.builder()
            .id(UUID.fromString("a78d7de4-dbf1-4818-b6cc-4dba7e78cdf2"))
            .totalAmount(new BigDecimal("199.99"))
            .payment(new Payment())
            .build();

    @Test
    void createsAnInrOrderInPaiseAndStoresItsGatewayId() {
        gateway.expect(requestTo("https://api.razorpay.com/v1/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"amount":19999,"currency":"INR","receipt":"a78d7de4-dbf1-4818-b6cc-4dba7e78cdf2"}
                        """))
                .andRespond(withSuccess("""
                        {"id":"order_test","entity":"order","status":"created"}
                        """, MediaType.APPLICATION_JSON));

        var checkout = razorpay.createOrder(order);
        assertEquals("order_test", order.getPayment().getRazorpayOrderId());
        assertEquals("19999", checkout.get("amount"));
        assertEquals("rzp_test_shopverse", checkout.get("key"));
        assertFalse(checkout.containsValue("test-secret"));
        gateway.verify();
    }

    @Test
    void verifiesTheSignatureAgainstTheStoredGatewayOrder() {
        order.getPayment().setRazorpayOrderId("order_test");
        String signature = "764e169cd5d00e82b751f73664ad3263fbd36344bbc38451167bbf5a7cb2dd29";
        assertDoesNotThrow(() -> razorpay.verifySignature(order, "pay_test", signature));
        order.getPayment().setRazorpayOrderId("order_other");
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> razorpay.verifySignature(order, "pay_test", signature)).getStatusCode());
    }

    @Test
    void acceptsACapturedPaymentMatchingTheOrderAndAmount() {
        mockPayment("captured", 19999);
        assertDoesNotThrow(() -> razorpay.verifyCapturedPayment(order, "pay_test"));
        gateway.verify();
    }

    @Test
    void requiresCaptureBeforeConfirmation() {
        mockPayment("authorized", 19999);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> razorpay.verifyCapturedPayment(order, "pay_test")).getStatusCode());
        gateway.verify();
    }

    @Test
    void rejectsACapturedPaymentWithTheWrongAmount() {
        mockPayment("captured", 100);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> razorpay.verifyCapturedPayment(order, "pay_test")).getStatusCode());
        gateway.verify();
    }

    @Test
    void keepsCheckoutDisabledForLiveOrMissingKeys() {
        assertFalse(new RazorpayService("rzp_live_shopverse", "secret").isEnabled());
        assertFalse(new RazorpayService("rzp_test_shopverse", "").isEnabled());
    }

    private void mockPayment(String status, int amount) {
        order.getPayment().setRazorpayOrderId("order_test");
        gateway.expect(requestTo("https://api.razorpay.com/v1/payments/pay_test"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"pay_test","order_id":"order_test","amount":%d,"currency":"INR","status":"%s","captured":true}
                        """.formatted(amount, status), MediaType.APPLICATION_JSON));
    }
}
