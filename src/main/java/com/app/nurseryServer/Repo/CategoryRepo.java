package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoryRepo extends JpaRepository<Category, UUID> {
    Optional<Category> findByCategoryId(String categoryId);
    Optional<Category> findByName(String name);
    boolean existsByName(String name);

    void deleteCategoryByCategoryId(String categoryId);

    boolean existsByCategoryId(String categoryId);
}
