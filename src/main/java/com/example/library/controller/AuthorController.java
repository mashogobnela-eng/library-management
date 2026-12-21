package com.example.library.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import com.example.library.dto.AuthorRequest;
import com.example.library.dto.AuthorResponse;
import com.example.library.dto.BookResponse;
import com.example.library.dto.PageResponse;
import com.example.library.service.AuthorService;
import com.example.library.service.BookService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/** REST API for authors. */
@RestController
@RequestMapping("/api/authors")
public class AuthorController {

    private final AuthorService authorService;
    private final BookService bookService;

    public AuthorController(AuthorService authorService, BookService bookService) {
        this.authorService = authorService;
        this.bookService = bookService;
    }

    /** Example: GET /api/authors?name=or&amp;page=0&amp;size=5&amp;sortBy=birthYear&amp;direction=desc */
    @Operation(summary = "Get authors")
    @GetMapping
    public PageResponse<AuthorResponse> getAuthors(
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "lastName") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        return authorService.findAuthors(name, page, size, sortBy, direction);
    }

    @Operation(summary = "Get author")
    @GetMapping("/{id}")
    public AuthorResponse getAuthor(@PathVariable Long id) {
        return authorService.findById(id);
    }

    /** Books of one author, paginated; {@code fromYear} keeps only books published in or after that year. */
    @Operation(summary = "Get author books")
    @GetMapping("/{id}/books")
    public PageResponse<BookResponse> getAuthorBooks(
            @PathVariable Long id,
            @RequestParam(required = false) Integer fromYear,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "publicationYear") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        return bookService.findBooksByAuthor(id, fromYear, page, size, sortBy, direction);
    }

    /** Authors with at least {@code minBooks} books. */
    @Operation(summary = "Get prolific authors")
    @GetMapping("/prolific")
    public List<AuthorResponse> getProlificAuthors(@RequestParam(defaultValue = "2") @Min(1) int minBooks) {
        return authorService.findProlificAuthors(minBooks);
    }

    @Operation(summary = "Create author", security = @SecurityRequirement(name = "basicAuth"))
    @PostMapping
    public ResponseEntity<AuthorResponse> createAuthor(@Valid @RequestBody AuthorRequest request) {
        AuthorResponse created = authorService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "Update author", security = @SecurityRequirement(name = "basicAuth"))
    @PutMapping("/{id}")
    public AuthorResponse updateAuthor(@PathVariable Long id, @Valid @RequestBody AuthorRequest request) {
        return authorService.update(id, request);
    }

    @Operation(summary = "Delete author", security = @SecurityRequirement(name = "basicAuth"))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAuthor(@PathVariable Long id) {
        authorService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
