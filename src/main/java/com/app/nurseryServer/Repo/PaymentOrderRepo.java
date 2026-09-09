package com.app.nurseryServer.Repo;

import com.app.nurseryServer.dto.PaymentStatus;
import com.app.nurseryServer.model.PaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentOrderRepo extends JpaRepository<PaymentOrder, UUID> {
    Optional<PaymentOrder> findByPaymentOrderId(String paymentOrderId);
    Optional<PaymentOrder> findByRazorpayOrderId(String razorpayOrderId);
    Optional<PaymentOrder> findByRazorpayPaymentId(String razorpayPaymentId);
    List<PaymentOrder> findByStatus(PaymentStatus status);
    Optional<PaymentOrder> findByOrder_Id(UUID orderId);
    Optional<PaymentOrder> findByReceipt(String receipt);
}
