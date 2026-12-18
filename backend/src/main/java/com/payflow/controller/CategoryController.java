package com.payflow.controller;

import java.util.List;

import com.payflow.dto.CategoryOptionResponse;
import com.payflow.service.CategoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryOptionResponse> getCategories() {
        return categoryService.listCategories();
    }
}
