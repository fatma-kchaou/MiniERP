package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.CategoryRepository;
import com.app.erp.domain.Category;
import com.app.erp.usecase.exception.BadRequestException;
import com.app.erp.usecase.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    public Category getCategoryById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
    }

    @Transactional
    public Category createCategory(Category category) {
        if (category.getName() == null || category.getName().trim().isEmpty()) {
            throw new BadRequestException("Category name is required");
        }

        if (categoryRepository.existsByName(category.getName())) {
            throw new BadRequestException("Category with name '" + category.getName() + "' already exists");
        }

        return categoryRepository.save(category);
    }

    @Transactional
    public Category updateCategory(Long id, Category categoryDetails) {
        Category category = getCategoryById(id);

        if (categoryDetails.getName() != null && !categoryDetails.getName().trim().isEmpty()) {
            // Check if name is being changed and if new name already exists
            if (!category.getName().equals(categoryDetails.getName())
                    && categoryRepository.existsByName(categoryDetails.getName())) {
                throw new BadRequestException("Category with name '" + categoryDetails.getName() + "' already exists");
            }
            category.setName(categoryDetails.getName());
        }

        if (categoryDetails.getDescription() != null) {
            category.setDescription(categoryDetails.getDescription());
        }

        return categoryRepository.save(category);
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = getCategoryById(id);

        if (!category.getProducts().isEmpty()) {
            throw new BadRequestException("Cannot delete category with existing products. Please reassign or delete products first.");
        }

        categoryRepository.delete(category);
    }

    public long countCategories() {
        return categoryRepository.count();
    }
}
