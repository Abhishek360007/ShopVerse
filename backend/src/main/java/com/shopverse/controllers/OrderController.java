package com.shopverse.controllers;

import com.stripe.model.PaymentIntent;
import com.shopverse.auth.dto.OrderResponse;
import com.shopverse.dto.OrderDetails;
import com.shopverse.dto.OrderItemDetail;
import com.shopverse.dto.OrderRequest;
import com.shopverse.entities.Order;
import com.shopverse.services.OrderService;
import com.shopverse.services.RazorpayService;
import com.shopverse.services.PaymentIntentService;
import org.apache.coyote.BadRequestException;
import org.apache.coyote.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/order")
@CrossOrigin
public class OrderController {


    @Autowired
    OrderService orderService;

    @Autowired
    RazorpayService razorpayService;

    @GetMapping("/razorpay")
    public Map<String, Boolean> razorpayAvailability() {
        return Map.of("enabled", razorpayService.isEnabled());
    }

    @PostMapping("/{id}/razorpay")
    public Map<String, String> confirmRazorpayPayment(@PathVariable UUID id,
                                                     @RequestBody RazorpayConfirmation request, Principal principal) {
        return orderService.confirmRazorpayPayment(id, request.paymentId(), request.signature(), principal);
    }

    public record RazorpayConfirmation(String paymentId, String signature) {}



    @PostMapping
    public ResponseEntity<?> createOrder(@RequestBody OrderRequest orderRequest, Principal principal) {
        OrderResponse orderResponse = orderService.createOrder(orderRequest,principal);
            //return new ResponseEntity<>(order, HttpStatus.CREATED);

        return new ResponseEntity<>(orderResponse,HttpStatus.OK);
    }

    @PostMapping("/update-payment")
    public ResponseEntity<?> updatePaymentStatus(@RequestBody Map<String,String> request){
        Map<String,String> response = orderService.updateStatus(request.get("paymentIntent"),request.get("status"));
        return new ResponseEntity<>(response,HttpStatus.OK);
    }

    @PostMapping("/cancel/{id}")
    public ResponseEntity<?> cancelOrder(@PathVariable UUID id,Principal principal){
        orderService.cancelOrder(id,principal);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @GetMapping("/{id}")
    public OrderDetails getOrder(@PathVariable UUID id, Principal principal) {
        return orderService.getOrderForUser(id, principal.getName());
    }

    @GetMapping("/user")
    public ResponseEntity<List<OrderDetails>> getOrderByUser(Principal principal) {
        List<OrderDetails> orders = orderService.getOrdersByUser(principal.getName());
        return new ResponseEntity<>(orders, HttpStatus.OK);
    }

}
