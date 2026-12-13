package com.example.library.dto;

import com.example.library.entity.Category;

/** Outgoing representation of a category. */
public record CategoryResponse(Long id, String name, String description, int bookCount) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getBooks().size());
    }
}
