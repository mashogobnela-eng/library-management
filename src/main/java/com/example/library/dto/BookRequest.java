package com.example.library.dto;

import com.example.library.entity.Book;
import com.example.library.entity.Category;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Incoming data for creating or updating a book.
 * Bound from JSON (@RequestBody) or from a multipart/form-data form (@ModelAttribute).
 */
public class BookRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must be at most 200 characters")
    private String title;

    @NotBlank(message = "ISBN is required")
    // "^$|" lets an empty value through here so a blank ISBN only reports "ISBN is required"
    @Pattern(regexp = "^$|^(97[89])?\\d{9}[\\dX]$",
            message = "ISBN must be 10 or 13 characters without dashes, e.g. 9780451524935")
    private String isbn;

    @NotNull(message = "Publication year is required")
    @Min(value = 1450, message = "Publication year must be 1450 or later")
    @Max(value = 2100, message = "Publication year must be 2100 or earlier")
    private Integer publicationYear;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    @Digits(integer = 8, fraction = 2, message = "Price can have at most 2 decimal places")
    private BigDecimal price;

    @Positive(message = "Page count must be a positive number")
    @Max(value = 20000, message = "Page count must be at most 20000")
    private Integer pageCount;

    @Size(max = 2000, message = "Description must be at most 2000 characters")
    private String description;

    @NotNull(message = "Author is required")
    @Positive(message = "Author id must be a positive number")
    private Long authorId;

    @NotEmpty(message = "Select at least one category")
    private Set<Long> categoryIds = new HashSet<>();

    public BookRequest() {
    }

    /** Pre-fills the edit form from an existing book. */
    public static BookRequest fromEntity(Book book) {
        BookRequest request = new BookRequest();
        request.setTitle(book.getTitle());
        request.setIsbn(book.getIsbn());
        request.setPublicationYear(book.getPublicationYear());
        request.setPrice(book.getPrice());
        request.setPageCount(book.getPageCount());
        request.setDescription(book.getDescription());
        request.setAuthorId(book.getAuthor().getId());
        request.setCategoryIds(book.getCategories().stream()
                .map(Category::getId)
                .collect(Collectors.toCollection(HashSet::new)));
        return request;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public Integer getPublicationYear() {
        return publicationYear;
    }

    public void setPublicationYear(Integer publicationYear) {
        this.publicationYear = publicationYear;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getPageCount() {
        return pageCount;
    }

    public void setPageCount(Integer pageCount) {
        this.pageCount = pageCount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public void setAuthorId(Long authorId) {
        this.authorId = authorId;
    }

    public Set<Long> getCategoryIds() {
        return categoryIds;
    }

    public void setCategoryIds(Set<Long> categoryIds) {
        this.categoryIds = categoryIds;
    }
}
