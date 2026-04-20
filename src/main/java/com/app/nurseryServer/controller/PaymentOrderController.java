package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.PaymentOrderService;
import com.app.nurseryServer.Service.OrderService;
import com.app.nurseryServer.dto.*;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.MyUserDetails;
import com.app.nurseryServer.config.RazorpayConfig;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payment-orders")
public class PaymentOrderController {

    private final PaymentOrderService paymentOrderService;
    private final OrderService orderService;
    private final RazorpayConfig razorpayConfig;

    public PaymentOrderController(
            PaymentOrderService paymentOrderService,
            OrderService orderService,
            RazorpayConfig razorpayConfig) {
        this.paymentOrderService = paymentOrderService;
        this.orderService = orderService;
        this.razorpayConfig = razorpayConfig;
    }

    // Create Razorpay order when customer clicks Pay Now
    @PostMapping("/initiate")
    public ResponseEntity<?> initiatePayment(
            @RequestBody PaymentInitiateRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "User not authenticated"));
        }

        try {
            Order order = orderService.getOrderByOrderId(request.orderId());

            // Verify user owns this order
            if (!order.getUser().getUserId().equals(userDetails.getUser().getUserId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "You don't have access to this order"));
            }

            // Create payment record in database
            PaymentOrder paymentOrder = new PaymentOrder();
            paymentOrder.setAmount(order.getTotalPrice());
            paymentOrder.setCurrency("INR");
            paymentOrder.setUsername(userDetails.getUser().getName());
            paymentOrder.setEmail(request.email());
            paymentOrder.setMobileNumber(request.phoneNumber());
            paymentOrder.setReceipt(order.getOrderId());
            paymentOrder.setOrder(order);

            // Send to Razorpay and get order ID
            PaymentOrder savedPaymentOrder = paymentOrderService.initiatePayment(paymentOrder);

            // Return payment details for frontend modal
            PaymentInitiateResponse response = new PaymentInitiateResponse(
                    savedPaymentOrder.getRazorpayOrderId(),
                    razorpayConfig.getKeyId(),
                    savedPaymentOrder.getAmount(),
                    savedPaymentOrder.getCurrency(),
                    savedPaymentOrder.getPaymentOrderId(),
                    savedPaymentOrder.getUsername(),
                    savedPaymentOrder.getEmail(),
                    savedPaymentOrder.getMobileNumber()
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Payment initiated successfully",
                    "data", response
            ));

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // Verify payment signature and mark as PAID
    @PostMapping("/verify-payment")
    public ResponseEntity<?> verifyPayment(
            @RequestBody PaymentVerificationRequest request) {
        try {
            // Verify signature (fraud protection) and update status to PAID
            PaymentOrder paymentOrder = paymentOrderService.verifyAndCompletePayment(
                    request.razorpayOrderId(),
                    request.razorpayPaymentId(),
                    request.razorpaySignature()
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Payment verified successfully!",
                    "paymentOrderId", paymentOrder.getPaymentOrderId(),
                    "status", paymentOrder.getStatus().toString(),
                    "amount", paymentOrder.getAmount()
            ));

        } catch (RuntimeException e) {
            if (e.getMessage().contains("FRAUD")) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Payment verification failed - Fraud detected!"));
            }
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // Handle payment failure (user cancelled or payment declined)
    @PostMapping("/payment-failed")
    public ResponseEntity<?> paymentFailed(
            @RequestParam String razorpayOrderId,
            @RequestParam(required = false) String errorReason) {
        try {
            paymentOrderService.markPaymentFailed(razorpayOrderId, errorReason);
            return ResponseEntity.ok(Map.of(
                    "message", "Payment marked as failed",
                    "status", "FAILED"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

}
