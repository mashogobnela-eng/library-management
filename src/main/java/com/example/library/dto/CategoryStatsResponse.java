package com.example.library.dto;

/**
 * Result row of {@code CategoryRepository.findCategoryStatistics()}.
 * {@code averagePrice} is null for a category without books.
 */
public record CategoryStatsResponse(Long categoryId, String categoryName, Long bookCount, Double averagePrice) {
}
