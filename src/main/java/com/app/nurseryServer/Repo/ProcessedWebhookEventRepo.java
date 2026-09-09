package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.ProcessedWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedWebhookEventRepo extends JpaRepository<ProcessedWebhookEvent, UUID> {
    boolean existsByRazorpayEventId(String razorpayEventId);
}
