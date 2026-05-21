package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.PaymentOrderRepo;
import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.dto.OrderCreateRequest;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.dto.PaymentInitiateRequest;
import com.app.nurseryServer.dto.PaymentStatus;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.User;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.List;

@Service
@Transactional
public class PaymentOrderService {

    private final PaymentOrderRepo paymentOrderRepo;
    private final OrderRepo orderRepo;
    private final RazorpayService razorpayService;
    private final OrderService orderService;

    public PaymentOrderService(PaymentOrderRepo paymentOrderRepo, OrderRepo orderRepo, RazorpayService razorpayService, OrderService orderService) {
        this.paymentOrderRepo = paymentOrderRepo;
        this.orderRepo = orderRepo;
        this.razorpayService = razorpayService;
        this.orderService = orderService;
    }



    public List<PaymentOrder> getPaymentOrdersByOrderId(java.util.UUID orderId) {
        return paymentOrderRepo.findByOrderId(orderId);
    }

    public PaymentOrder initiatePayment(User user, OrderCreateRequest orderRequest, PaymentInitiateRequest request) {
        try {
            Order tempOrder = orderService.calculateOrderAmounts(orderRequest);
            
            PaymentOrder paymentOrder = new PaymentOrder();
            paymentOrder.setAmount(tempOrder.getTotalPrice());
            paymentOrder.setCurrency("INR");
            paymentOrder.setUsername(user.getName());
            paymentOrder.setEmail(request.email());
            paymentOrder.setMobileNumber(request.phoneNumber());
            paymentOrder.setReceipt("CART-" + System.currentTimeMillis());
            paymentOrder.setOrder(null);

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
            User user,
            OrderCreateRequest orderRequest) {

        boolean isSignatureValid = razorpayService.verifyPaymentSignature(
                razorpayOrderId,
                razorpayPaymentId,
                razorpaySignature
        );

        if (!isSignatureValid) {
            throw new RuntimeException("FRAUD DETECTED: Invalid payment signature!");
        }

        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found: " + razorpayOrderId));

        if (paymentOrder.getStatus() == PaymentStatus.PAID) {
            throw new RuntimeException("Payment already processed!");
        }

        paymentOrder.setRazorpayPaymentId(razorpayPaymentId);
        paymentOrder.setStatus(PaymentStatus.PAID);
        PaymentOrder savedPaymentOrder = paymentOrderRepo.save(paymentOrder);

        try {
            Order createdOrder = orderService.createOrderAfterPayment(user, orderRequest);
            createdOrder.setPricePaid(paymentOrder.getAmount());
            createdOrder.setStatus(OrderStatus.CONFIRMED);
            Order savedOrder = orderRepo.save(createdOrder);
            
            paymentOrder.setOrder(savedOrder);
            paymentOrder.setReceipt(savedOrder.getOrderId());
            paymentOrderRepo.save(paymentOrder);
            
            System.out.println("Order " + savedOrder.getOrderId() + " created. Status: CONFIRMED");
        } catch (Exception e) {
            System.err.println("CRITICAL: Payment succeeded but order creation failed: " + e.getMessage());
            throw new RuntimeException("Payment successful but order creation failed. Contact support. Payment ID: " + razorpayPaymentId);
        }

        return savedPaymentOrder;
    }
    public void markPaymentFailed(String razorpayOrderId, String errorReason) {
        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));

        paymentOrder.setStatus(PaymentStatus.FAILED);
        System.err.println("Payment failed for order " + razorpayOrderId + ": " + errorReason);

        paymentOrderRepo.save(paymentOrder);
    }

    // Refund all payments for an order (called when order is cancelled)
    public void refundPaymentsForOrder(java.util.UUID orderId) {
        try {
            List<PaymentOrder> paymentOrders = paymentOrderRepo.findByOrderId(orderId);
            for (PaymentOrder paymentOrder : paymentOrders) {
                if (paymentOrder.getStatus() == PaymentStatus.PAID ||
                        paymentOrder.getStatus() == PaymentStatus.ADVANCE_PAID) {
                    paymentOrder.setStatus(PaymentStatus.REFUNDED);
                    paymentOrderRepo.save(paymentOrder);
                }
            }
        } catch (Exception e) {
            System.err.println("Warning: Failed to process refund: " + e.getMessage());
        }
    }

    public String processRefund(String razorpayPaymentId, java.math.BigDecimal refundAmount) {
        try {
            String refundId = razorpayService.refundPayment(razorpayPaymentId, refundAmount);
            System.out.println("Refund processed: " + refundId);
            return refundId;
        } catch (Exception e) {
            throw new RuntimeException("Failed to process refund: " + e.getMessage());
        }
    }

    public void updatePaymentOrder(PaymentOrder paymentOrder) {
        paymentOrderRepo.save(paymentOrder);
    }

}
