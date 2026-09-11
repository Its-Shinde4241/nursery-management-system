package com.app.nurseryServer.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Getter
@Configuration
public class RazorpayConfig {

    // Getters for accessing in services
    @Value("${razorpay.key.id}")
    public String keyId;

    @Value("${razorpay.key.secret}")
    public String keySecret;

    @Value("${payment.currency:INR}")
    public String currency;

    @Value("${razorpay.webhook.secret:}")
    private String webhookSecret;

}
