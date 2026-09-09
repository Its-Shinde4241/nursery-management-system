package com.app.nurseryServer.Service;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import com.app.nurseryServer.config.RazorpayConfig;
import com.app.nurseryServer.model.PaymentOrder;

import java.math.BigDecimal;

@Service
public class RazorpayService {

    private final RazorpayConfig razorpayConfig;
    private final RazorpayClient razorpayClient;

    public RazorpayService(RazorpayConfig razorpayConfig) throws RazorpayException {
        this.razorpayConfig = razorpayConfig;
        //  Razorpay client
        this.razorpayClient = new RazorpayClient(
                razorpayConfig.getKeyId(),
                razorpayConfig.getKeySecret()
        );
    }

    /**
     * Create Razorpay Order
     * Called when customer clicks "Pay Now"
     * This creates an order in Razorpay (does NOT charge customer yet)
     */
    public String createRazorpayOrder(PaymentOrder paymentOrder) {
        try {
            JSONObject orderRequest = getJsonObject(paymentOrder);

            JSONObject response = razorpayClient.orders.create(orderRequest).toJson();

            String orderId = response.getString("id");
            System.out.println("Razorpay Order Created: " + orderId);

            return orderId;

        } catch (RazorpayException e) {
            System.err.println("❌ Razorpay Order Creation Failed: " + e.getMessage());
            throw new RuntimeException("Failed to create Razorpay order: " + e.getMessage());
        }
    }

    @NotNull
    private JSONObject getJsonObject(PaymentOrder paymentOrder) {
        long amountInPaise = paymentOrder.getAmount()
                .multiply(BigDecimal.valueOf(100))
                .longValue();

        JSONObject orderRequest = new JSONObject();
        orderRequest.put("amount", amountInPaise);
        orderRequest.put("currency", razorpayConfig.getCurrency());
        orderRequest.put("receipt", paymentOrder.getPaymentOrderId());
        orderRequest.put("payment_capture", 1);

        return orderRequest;
    }

    /**
     * Verify Payment Signature
     * CRITICAL SECURITY: Verify that payment came from Razorpay (not hacked)
     */
    public boolean verifyPaymentSignature(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature) {
        try {
            String signature = razorpayOrderId + "|" + razorpayPaymentId;

            boolean isValid = Utils.verifySignature(
                    signature,
                    razorpaySignature,
                    razorpayConfig.getKeySecret()
            );

            if (isValid) {
                System.out.println("Signature Verified Successfully");
            } else {
                System.err.println("❌ FRAUD DETECTED: Signature Mismatch!");
            }

            return isValid;

        } catch (Exception e) {
            System.err.println("❌ Signature Verification Error: " + e.getMessage());
            return false;
        }
    }

    /**
     * Verifies that an event was sent by Razorpay, using the webhook-specific
     * secret configured in the Razorpay dashboard.
     */
    public boolean verifyWebhookSignature(String payload, String signature) {
        if (signature == null || signature.isBlank()
                || razorpayConfig.getWebhookSecret() == null
                || razorpayConfig.getWebhookSecret().isBlank()) {
            return false;
        }

        try {
            return Utils.verifyWebhookSignature(
                    payload,
                    signature,
                    razorpayConfig.getWebhookSecret()
            );
        } catch (RazorpayException e) {
            return false;
        }
    }

    /**
     * Get Payment Details from Razorpay
     * Fetch full payment details (confirmation, method, etc.)
     */
    public JSONObject getPaymentDetails(String razorpayPaymentId) {
        try {
            JSONObject paymentDetails = razorpayClient.payments.fetch(razorpayPaymentId).toJson();
            System.out.println("Payment Details Fetched: " + razorpayPaymentId);
            return paymentDetails;
        } catch (RazorpayException e) {
            System.err.println("❌ Failed to fetch payment details: " + e.getMessage());
            throw new RuntimeException("Failed to fetch payment details: " + e.getMessage());
        }
    }

    /**
     * Refund Payment
     * Called when customer cancels order (OrderService.cancelOrder)
     * Refunds the charged amount back to customer's card
     */
    public String refundPayment(String razorpayPaymentId, BigDecimal refundAmount) {
        try {
            // rupee to paise
            long amountInPaise = refundAmount
                    .multiply(BigDecimal.valueOf(100))
                    .longValue();

            JSONObject refundRequest = new JSONObject();
            refundRequest.put("amount", amountInPaise);
            refundRequest.put("speed", "optimized"); // Fast refund

            JSONObject response = razorpayClient.payments.refund(razorpayPaymentId, refundRequest).toJson();

            String refundId = response.getString("id");
            System.out.println("Refund Processed: " + refundId + " for amount: " + refundAmount);

            return refundId;
        } catch (RazorpayException e) {
            System.err.println("❌ Refund Failed: " + e.getMessage());
            throw new RuntimeException("Failed to refund payment: " + e.getMessage());
        }
    }

    /**
     * Helper: Convert paise to rupees
     * Used when displaying amounts
     */
    public static BigDecimal paiseToRupees(long paise) {
        return BigDecimal.valueOf(paise).divide(BigDecimal.valueOf(100));
    }

    /**
     * Helper: Convert rupees to paise
     * Used when sending to Razorpay API
     */
    public static long rupeesToPaise(BigDecimal rupees) {
        return rupees.multiply(BigDecimal.valueOf(100)).longValue();
    }
}
