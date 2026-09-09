package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.PaymentOrderService;
import com.app.nurseryServer.Service.RazorpayService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks")
public class RazorpayWebhookController {

    private final RazorpayService razorpayService;
    private final PaymentOrderService paymentOrderService;

    public RazorpayWebhookController(RazorpayService razorpayService,
                                     PaymentOrderService paymentOrderService) {
        this.razorpayService = razorpayService;
        this.paymentOrderService = paymentOrderService;
    }

    @PostMapping(value = "/razorpay", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> handleRazorpayWebhook(
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "x-razorpay-event-id", required = false) String eventId,
            @RequestBody String payload) {

        if (!razorpayService.verifyWebhookSignature(payload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (eventId == null || eventId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        paymentOrderService.handleWebhook(payload, eventId);
        return ResponseEntity.ok().build();
    }
}
