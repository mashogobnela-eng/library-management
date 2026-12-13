package com.example.library.dto;

import com.example.library.entity.Book;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Outgoing representation of a book, including its author and categories. */
public record BookResponse(
        Long id,
        String title,
        String isbn,
        Integer publicationYear,
        BigDecimal price,
        Integer pageCount,
        String description,
        String coverImage,
        String coverImageUrl,
        Long authorId,
        String authorName,
        List<CategoryRef> categories,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /** Short category reference used inside a book. */
    public record CategoryRef(Long id, String name) {
    }

    public static BookResponse from(Book book) {
        List<CategoryRef> categories = book.getCategories().stream()
                .map(category -> new CategoryRef(category.getId(), category.getName()))
                .sorted(Comparator.comparing(CategoryRef::name))
                .toList();
        String coverUrl = book.getCoverImage() == null ? null : "/uploads/" + book.getCoverImage();
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getIsbn(),
                book.getPublicationYear(),
                book.getPrice(),
                book.getPageCount(),
                book.getDescription(),
                book.getCoverImage(),
                coverUrl,
                book.getAuthor().getId(),
                book.getAuthor().getFullName(),
                categories,
                book.getCreatedAt(),
                book.getUpdatedAt());
    }
}
