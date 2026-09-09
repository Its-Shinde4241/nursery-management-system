package com.app.nurseryServer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Records accepted Razorpay webhook IDs to make retry delivery idempotent. */
@Entity
@Table(name = "processed_webhook_events")
@Getter
@Setter
@NoArgsConstructor
public class ProcessedWebhookEvent {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "razorpay_event_id", nullable = false, unique = true, updatable = false)
    private String razorpayEventId;

    @Column(nullable = false)
    private String eventType;

    @CreationTimestamp
    @Column(updatable = false, nullable = false)
    private LocalDateTime createdAt;

    public ProcessedWebhookEvent(String razorpayEventId, String eventType) {
        this.razorpayEventId = razorpayEventId;
        this.eventType = eventType;
    }
}
