package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.CategoryRepo;
import com.app.nurseryServer.model.Category;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.List;

import org.springframework.lang.NonNull;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepo categoryRepo;

    public CategoryService(CategoryRepo categoryRepo) {
        this.categoryRepo = categoryRepo;
    }

    public Category createCategory(String name) {
        if (categoryRepo.existsByName(name)) {
            throw new RuntimeException("Category with name '" + name + "' already exists");
        }
        Category category = new Category();
        category.setName(name);
        return categoryRepo.save(category);
    }

    public List<Category> getAllCategories() {
        return categoryRepo.findAll();
    }

    public Category getCategoryByCategoryId(@NonNull String categoryId) {
        return categoryRepo.findByCategoryId(categoryId)
                .orElseThrow(() -> new RuntimeException("Category not found: " + categoryId));
    }


    public Category updateCategory(@NonNull String categoryId, String name) {
        Category category = getCategoryByCategoryId(categoryId);
        if (!category.getName().equals(name) && categoryRepo.existsByName(name)) {
            throw new RuntimeException("Category with name '" + name + "' already exists");
        }
        category.setName(name);
        return categoryRepo.save(category);
    }

    public void deleteCategory(@NonNull String id) {
        if (!categoryRepo.existsByCategoryId(id)) {
            throw new RuntimeException("Category not found");
        }
        categoryRepo.deleteCategoryByCategoryId(id);
    }
}
