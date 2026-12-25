package com.example.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Incoming data for creating or updating a category. */
public class CategoryRequest {

    @NotBlank(message = "{validation.category.name.required}")
    @Size(min = 2, max = 50, message = "{validation.category.name.size}")
    private String name;

    @Size(max = 255, message = "{validation.category.description.size}")
    private String description;

    public CategoryRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
