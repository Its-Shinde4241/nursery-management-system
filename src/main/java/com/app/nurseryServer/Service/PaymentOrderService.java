package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.PaymentOrderRepo;
import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.dto.PaymentStatus;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.model.Order;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.List;

@Service
@Transactional
public class PaymentOrderService {

    private final PaymentOrderRepo paymentOrderRepo;
    private final OrderRepo orderRepo;
    private final RazorpayService razorpayService;

    public PaymentOrderService(PaymentOrderRepo paymentOrderRepo, OrderRepo orderRepo, RazorpayService razorpayService) {
        this.paymentOrderRepo = paymentOrderRepo;
        this.orderRepo = orderRepo;
        this.razorpayService = razorpayService;
    }



    public List<PaymentOrder> getPaymentOrdersByOrderId(java.util.UUID orderId) {
        return paymentOrderRepo.findByOrderId(orderId);
    }


    // Called when customer clicks "Pay Now"
    public PaymentOrder initiatePayment(PaymentOrder paymentOrder) {
        try {
            String razorpayOrderId = razorpayService.createRazorpayOrder(paymentOrder);

            paymentOrder.setRazorpayOrderId(razorpayOrderId);
            paymentOrder.setStatus(PaymentStatus.CREATED);  // Mark as created in Razorpay

            return paymentOrderRepo.save(paymentOrder);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initiate payment: " + e.getMessage());
        }
    }

    // Called after customer completes Razorpay payment
    public PaymentOrder verifyAndCompletePayment(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature) {

        //  Verify Signature (Prevent Fraud)
        boolean isSignatureValid = razorpayService.verifyPaymentSignature(
                razorpayOrderId,
                razorpayPaymentId,
                razorpaySignature
        );

        if (!isSignatureValid) {
            throw new RuntimeException("❌ FRAUD DETECTED: Invalid payment signature!");
        }

        //  Find PaymentOrder by Razorpay Order ID
        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found: " + razorpayOrderId));

        //  Check for Duplicate Processing
        if (paymentOrder.getStatus() == PaymentStatus.PAID) {
            throw new RuntimeException("⚠️  Payment already processed!");
        }

        //  Update Payment Order with Razorpay Details
        paymentOrder.setRazorpayPaymentId(razorpayPaymentId);
        paymentOrder.setStatus(PaymentStatus.PAID);  // Payment successful!
        PaymentOrder savedPaymentOrder = paymentOrderRepo.save(paymentOrder);

        //  Update Order Table - Mark as CONFIRMED and set price paid
        if (paymentOrder.getOrder() != null) {
            Order order = paymentOrder.getOrder();
            order.setStatus(OrderStatus.CONFIRMED);  // Order confirmed after payment
            order.setPricePaid(paymentOrder.getAmount());  // Set amount paid
            orderRepo.save(order);
            System.out.println("Order " + order.getOrderId() + " updated: status=CONFIRMED, pricePaid=" + paymentOrder.getAmount());
        }

        return savedPaymentOrder;
    }

    // STEP 3: Handle Failed Payments
    public void markPaymentFailed(String razorpayOrderId, String errorReason) {
        PaymentOrder paymentOrder = paymentOrderRepo
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new RuntimeException("Payment order not found"));

        paymentOrder.setStatus(PaymentStatus.FAILED);
        System.err.println("Payment failed for order " + razorpayOrderId + ": " + errorReason);

        paymentOrderRepo.save(paymentOrder);
    }

    // STEP 4: Process Refund of Payment
    // Called from OrderService.cancelOrder()
    public String processRefund(String razorpayPaymentId, java.math.BigDecimal refundAmount) {
        try {
            String refundId = razorpayService.refundPayment(razorpayPaymentId, refundAmount);
            System.out.println("Refund processed: " + refundId);
            return refundId;
        } catch (Exception e) {
            throw new RuntimeException("Failed to process refund: " + e.getMessage());
        }
    }

    // ======================== Generic Update Methods ========================
    public void updatePaymentOrder(PaymentOrder paymentOrder) {
        paymentOrderRepo.save(paymentOrder);
    }

}
