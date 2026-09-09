package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.PaymentOrderRepo;
import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.Repo.ProcessedWebhookEventRepo;
import com.app.nurseryServer.Repo.UserRepo;
import com.app.nurseryServer.dto.OrderCreateRequest;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.dto.PaymentInitiateRequest;
import com.app.nurseryServer.dto.PaymentStatus;
import com.app.nurseryServer.dto.CheckoutSnapshot;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.User;
import com.app.nurseryServer.model.ProcessedWebhookEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class PaymentOrderService {

    private final PaymentOrderRepo paymentOrderRepo;
    private final OrderRepo orderRepo;
    private final UserRepo userRepo;
    private final ProcessedWebhookEventRepo processedWebhookEventRepo;
    private final RazorpayService razorpayService;
    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    @Value("${payment.timeout:600}")
    private long paymentTimeoutSeconds;

    public PaymentOrderService(PaymentOrderRepo paymentOrderRepo, OrderRepo orderRepo,
                               UserRepo userRepo, ProcessedWebhookEventRepo processedWebhookEventRepo,
                               RazorpayService razorpayService, OrderService orderService,
                               ObjectMapper objectMapper) {
        this.paymentOrderRepo = paymentOrderRepo;
        this.orderRepo = orderRepo;
        this.userRepo = userRepo;
        this.processedWebhookEventRepo = processedWebhookEventRepo;
        this.razorpayService = razorpayService;
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }



    public List<PaymentOrder> getPaymentOrdersByOrderId(java.util.UUID orderId) {
        return paymentOrderRepo.findByOrder_Id(orderId)
                .map(List::of)
                .orElseGet(List::of);
    }

    public PaymentOrder initiatePayment(User user, OrderCreateRequest orderRequest, PaymentInitiateRequest request) {
        CheckoutSnapshot checkoutSnapshot = orderService.reserveStockAndCreateSnapshot(orderRequest);
        try {
            PaymentOrder paymentOrder = new PaymentOrder();
            paymentOrder.setAmount(checkoutSnapshot.totalPrice());
            paymentOrder.setCurrency("INR");
            paymentOrder.setUsername(user.getName());
            paymentOrder.setEmail(user.getEmail());
            paymentOrder.setMobileNumber(user.getPhoneNumber());
            paymentOrder.setCheckoutSnapshot(serializeCheckoutSnapshot(checkoutSnapshot));
            paymentOrder.setExpiresAt(LocalDateTime.now().plusSeconds(paymentTimeoutSeconds));
            paymentOrder.setStatus(PaymentStatus.PENDING);
            paymentOrder.setOrder(null);

            // Persist first so the generated paymentOrderId can be used as the
            // Razorpay receipt and traced back to this immutable checkout.
            paymentOrder = paymentOrderRepo.saveAndFlush(paymentOrder);
            paymentOrder.setReceipt("CHECKOUT-" + paymentOrder.getPaymentOrderId());

            String razorpayOrderId = razorpayService.createRazorpayOrder(paymentOrder);
            paymentOrder.setRazorpayOrderId(razorpayOrderId);
            paymentOrder.setStatus(PaymentStatus.CREATED);

            return paymentOrderRepo.save(paymentOrder);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initiate payment: " + e.getMessage());
        }
    }
    
    public PaymentOrder initiatePaymentLegacy(PaymentOrder paymentOrder) {
        try {
            String razorpayOrderId = razorpayService.createRazorpayOrder(paymentOrder);
            paymentOrder.setRazorpayOrderId(razorpayOrderId);
            paymentOrder.setStatus(PaymentStatus.CREATED);
            return paymentOrderRepo.save(paymentOrder);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initiate payment: " + e.getMessage());
        }
    }

    public PaymentOrder verifyAndCompletePayment(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature,
            User user) {

        boolean isSignatureValid = razorpayService.verifyPaymentSignature(
                razorpayOrderId,
                razorpayPaymentId,
                razorpaySignature
        );

        if (!isSignatureValid) {
            throw new RuntimeException("FRAUD DETECTED: Invalid payment signature!");
        }

        return confirmCapturedPayment(razorpayOrderId, razorpayPaymentId, user, razorpaySignature);
    }

    /**
     * Shared confirmation path used by a verified browser callback and a
     * signed Razorpay webhook. It creates an order at most once.
     */
    private PaymentOrder confirmCapturedPayment(
            String razorpayOrderId,
            String razorpayPaymentId,
            User authenticatedUser,
            String razorpaySignature) {

        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found: " + razorpayOrderId));

        if (authenticatedUser != null && (paymentOrder.getEmail() == null
                || !paymentOrder.getEmail().equalsIgnoreCase(authenticatedUser.getEmail()))) {
            throw new RuntimeException("Unauthorized payment verification attempt");
        }

        paymentOrderRepo.findByRazorpayPaymentId(razorpayPaymentId)
                .ifPresent(existing -> {
                    if (!existing.getRazorpayOrderId().equals(razorpayOrderId)) {
                        throw new RuntimeException("Payment ID already used by another order");
                    }
                });

        if (paymentOrder.getStatus() == PaymentStatus.PAID) {
            if (!razorpayPaymentId.equals(paymentOrder.getRazorpayPaymentId())) {
                throw new RuntimeException("Payment order has already been completed with another payment ID");
            }
            return paymentOrder;
        }

        if (paymentOrder.getStatus() == PaymentStatus.FAILED || paymentOrder.getStatus() == PaymentStatus.EXPIRED) {
            throw new RuntimeException("This payment attempt is no longer active");
        }
        if (paymentOrder.getExpiresAt() != null && paymentOrder.getExpiresAt().isBefore(LocalDateTime.now())) {
            expirePaymentOrder(paymentOrder);
            throw new RuntimeException("This payment attempt has expired");
        }

        CheckoutSnapshot checkoutSnapshot = deserializeCheckoutSnapshot(paymentOrder);
        BigDecimal expectedAmount = checkoutSnapshot.totalPrice().setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal initiatedAmount = paymentOrder.getAmount().setScale(2, java.math.RoundingMode.HALF_UP);
        if (expectedAmount.compareTo(initiatedAmount) != 0) {
            throw new RuntimeException("Order amount mismatch. Payment verification rejected.");
        }

        JSONObject paymentDetails = razorpayService.getPaymentDetails(razorpayPaymentId);
        if (!"captured".equalsIgnoreCase(paymentDetails.optString("status"))) {
            throw new RuntimeException("Payment has not been captured");
        }
        long paidAmountInPaise = paymentDetails.getLong("amount");
        long expectedAmountInPaise = expectedAmount.multiply(BigDecimal.valueOf(100)).longValue();
        String paidOrderId = paymentDetails.optString("order_id", "");
        if (!razorpayOrderId.equals(paidOrderId)) {
            throw new RuntimeException("Payment order mismatch. Verification rejected.");
        }
        if (paidAmountInPaise != expectedAmountInPaise) {
            throw new RuntimeException("Paid amount does not match initiated amount.");
        }

        try {
            User orderUser = authenticatedUser != null ? authenticatedUser : userRepo
                    .findByEmail(paymentOrder.getEmail())
                    .orElseThrow(() -> new RuntimeException("Payment user no longer exists"));
            Order createdOrder = orderService.createOrderFromPaidCheckout(orderUser, checkoutSnapshot);
            createdOrder.setPricePaid(paymentOrder.getAmount());
            createdOrder.setStatus(OrderStatus.CONFIRMED);
            Order savedOrder = orderRepo.save(createdOrder);
            
            paymentOrder.setRazorpayPaymentId(razorpayPaymentId);
            if (razorpaySignature != null) {
                paymentOrder.setRazorpaySignature(razorpaySignature);
            }
            paymentOrder.setStatus(PaymentStatus.PAID);
            paymentOrder.setOrder(savedOrder);
            paymentOrder.setReceipt(savedOrder.getOrderId());
            PaymentOrder savedPaymentOrder = paymentOrderRepo.save(paymentOrder);
            
            System.out.println("Order " + savedOrder.getOrderId() + " created. Status: CONFIRMED");
            return savedPaymentOrder;
        } catch (Exception e) {
            System.err.println("CRITICAL: Payment succeeded but order creation failed: " + e.getMessage());
            throw new RuntimeException("Payment successful but order creation failed. Contact support. Payment ID: " + razorpayPaymentId);
        }
    }
    public void markPaymentFailed(String razorpayOrderId, String errorReason) {
        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));

        // Razorpay webhooks can be retried or delivered after a later success
        // event. Never regress a successfully captured or refunded payment.
        if (paymentOrder.getStatus() == PaymentStatus.PAID
                || paymentOrder.getStatus() == PaymentStatus.REFUNDED
                || paymentOrder.getStatus() == PaymentStatus.FAILED
                || paymentOrder.getStatus() == PaymentStatus.EXPIRED) {
            return;
        }

        orderService.releaseReservedStock(deserializeCheckoutSnapshot(paymentOrder));
        paymentOrder.setStatus(PaymentStatus.FAILED);
        System.err.println("Payment failed for order " + razorpayOrderId + ": " + errorReason);

        paymentOrderRepo.save(paymentOrder);
    }

    /**
     * Applies supported Razorpay webhook events. The caller must verify the
     * webhook signature before this method is invoked.
     */
    public void handleWebhook(String payload, String eventId) {
        if (processedWebhookEventRepo.existsByRazorpayEventId(eventId)) {
            return;
        }

        JSONObject event = new JSONObject(payload);
        String eventType = event.optString("event");
        processedWebhookEventRepo.save(new ProcessedWebhookEvent(eventId, eventType));

        if (!"payment.failed".equals(eventType) && !"payment.captured".equals(eventType)) {
            return;
        }

        JSONObject payloadObject = event.optJSONObject("payload");
        JSONObject paymentObject = payloadObject == null ? null : payloadObject.optJSONObject("payment");
        JSONObject payment = paymentObject == null ? null : paymentObject.optJSONObject("entity");
        if (payment == null) {
            throw new IllegalArgumentException("Razorpay webhook does not contain a payment entity");
        }

        String razorpayOrderId = payment.optString("order_id");
        if (razorpayOrderId.isBlank()) {
            throw new IllegalArgumentException("Razorpay webhook does not contain an order ID");
        }

        if ("payment.failed".equals(eventType)) {
            markPaymentFailed(razorpayOrderId, payment.optString("error_description", "Payment failed"));
            return;
        }
        if ("payment.captured".equals(eventType)) {
            String razorpayPaymentId = payment.optString("id");
            if (razorpayPaymentId.isBlank()) {
                throw new IllegalArgumentException("Razorpay webhook does not contain a payment ID");
            }
            confirmCapturedPayment(razorpayOrderId, razorpayPaymentId, null, null);
        }
    }

    @Scheduled(fixedDelayString = "${payment.reservation-cleanup-interval-ms:60000}")
    public void expirePaymentReservations() {
        LocalDateTime now = LocalDateTime.now();
        for (PaymentOrder paymentOrder : paymentOrderRepo.findByStatus(PaymentStatus.CREATED)) {
            if (paymentOrder.getExpiresAt() != null && paymentOrder.getExpiresAt().isBefore(now)) {
                expirePaymentOrder(paymentOrder);
            }
        }
    }

    private void expirePaymentOrder(PaymentOrder paymentOrder) {
        if (paymentOrder.getStatus() != PaymentStatus.CREATED && paymentOrder.getStatus() != PaymentStatus.PENDING) {
            return;
        }
        orderService.releaseReservedStock(deserializeCheckoutSnapshot(paymentOrder));
        paymentOrder.setStatus(PaymentStatus.EXPIRED);
        paymentOrderRepo.save(paymentOrder);
    }

    private String serializeCheckoutSnapshot(CheckoutSnapshot checkoutSnapshot) {
        try {
            return objectMapper.writeValueAsString(checkoutSnapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to save checkout snapshot", e);
        }
    }

    private CheckoutSnapshot deserializeCheckoutSnapshot(PaymentOrder paymentOrder) {
        if (paymentOrder.getCheckoutSnapshot() == null || paymentOrder.getCheckoutSnapshot().isBlank()) {
            throw new IllegalStateException("Payment order has no checkout snapshot");
        }
        try {
            return objectMapper.readValue(paymentOrder.getCheckoutSnapshot(), CheckoutSnapshot.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Payment order has an invalid checkout snapshot", e);
        }
    }

    // Refund all payments for an order (called when order is cancelled)
    public void refundPaymentsForOrder(java.util.UUID orderId) {
        try {
            List<PaymentOrder> paymentOrders = paymentOrderRepo.findByOrder_Id(orderId)
                    .map(List::of)
                    .orElseGet(List::of);
            for (PaymentOrder paymentOrder : paymentOrders) {
                if (paymentOrder.getStatus() == PaymentStatus.PAID ||
                        paymentOrder.getStatus() == PaymentStatus.ADVANCE_PAID) {
                    if (paymentOrder.getRazorpayPaymentId() == null || paymentOrder.getRazorpayPaymentId().isBlank()) {
                        throw new RuntimeException("Cannot refund payment without Razorpay payment ID");
                    }
                    processRefund(paymentOrder.getRazorpayPaymentId(), paymentOrder.getAmount());
                    paymentOrder.setStatus(PaymentStatus.REFUNDED);
                    paymentOrderRepo.save(paymentOrder);
                }
            }
        } catch (Exception e) {
            System.err.println("Warning: Failed to process refund: " + e.getMessage());
        }
    }

    public void processRefund(String razorpayPaymentId, BigDecimal refundAmount) {
        try {
            String refundId = razorpayService.refundPayment(razorpayPaymentId, refundAmount);
            System.out.println("Refund processed: " + refundId);
        } catch (Exception e) {
            throw new RuntimeException("Failed to process refund: " + e.getMessage());
        }
    }

}
