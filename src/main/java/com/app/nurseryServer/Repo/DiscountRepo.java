package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.Discount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface DiscountRepo extends JpaRepository<Discount, UUID> {
    Optional<Discount> findByDiscountId(String discountId);
    Optional<Discount> findByCode(String code);
    boolean existsByCode(String code);
}
