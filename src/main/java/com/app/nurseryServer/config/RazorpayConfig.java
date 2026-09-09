package com.app.nurseryServer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RazorpayConfig {

    @Value("${razorpay.key.id}")
    public String keyId;

    @Value("${razorpay.key.secret}")
    public String keySecret;

    @Value("${payment.currency:INR}")
    public String currency;

    @Value("${razorpay.webhook.secret:}")
    private String webhookSecret;

    // Getters for accessing in services
    public String getKeyId() {
        return keyId;
    }

    public String getKeySecret() {
        return keySecret;
    }

    public String getCurrency() {
        return currency;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }
}
