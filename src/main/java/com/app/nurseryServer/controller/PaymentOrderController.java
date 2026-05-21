package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.PaymentOrderService;
import com.app.nurseryServer.dto.*;
import com.app.nurseryServer.model.PaymentOrder;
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
    private final RazorpayConfig razorpayConfig;

    public PaymentOrderController(
            PaymentOrderService paymentOrderService,
            RazorpayConfig razorpayConfig) {
        this.paymentOrderService = paymentOrderService;
        this.razorpayConfig = razorpayConfig;
    }

    // Initiate payment (NO order created yet)
    @PostMapping("/initiate")
    public ResponseEntity<?> initiatePayment(
            @RequestBody PaymentInitiateRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "User not authenticated"));
        }

        try {
            OrderCreateRequest orderRequest = new OrderCreateRequest(
                    request.items(),
                    request.address(),
                    request.discountCode()
            );
            
            PaymentOrder paymentOrder = paymentOrderService.initiatePayment(
                    userDetails.getUser(),
                    orderRequest,
                    request
            );

            PaymentInitiateResponse response = new PaymentInitiateResponse(
                    paymentOrder.getRazorpayOrderId(),
                    razorpayConfig.getKeyId(),
                    paymentOrder.getAmount(),
                    paymentOrder.getCurrency(),
                    paymentOrder.getPaymentOrderId(),
                    paymentOrder.getUsername(),
                    paymentOrder.getEmail(),
                    paymentOrder.getMobileNumber()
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

    // Verify payment and create order
    @PostMapping("/verify-payment")
    public ResponseEntity<?> verifyPayment(
            @RequestBody PaymentVerificationRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "User not authenticated"));
        }
        
        try {
            if (request.items() == null || request.items().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Cart items are required for order creation"));
            }
            
            // Reconstruct OrderCreateRequest from verification request
            OrderCreateRequest orderRequest = new OrderCreateRequest(
                    request.items(),
                    request.address(),
                    request.discountCode()
            );
            
            // Verify payment signature and create order
            PaymentOrder paymentOrder = paymentOrderService.verifyAndCompletePayment(
                    request.razorpayOrderId(),
                    request.razorpayPaymentId(),
                    request.razorpaySignature(),
                    userDetails.getUser(),
                    orderRequest
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Payment verified and order created successfully!",
                    "orderId", paymentOrder.getOrder().getOrderId(),
                    "paymentOrderId", paymentOrder.getPaymentOrderId(),
                    "status", paymentOrder.getStatus().toString(),
                    "amount", paymentOrder.getAmount()
            ));

        } catch (RuntimeException e) {
            if (e.getMessage() != null && e.getMessage().contains("FRAUD")) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Payment verification failed - Fraud detected!"));
            }
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Payment processing failed: " + e.getMessage()));
        }
    }

    // Handle payment failure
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
