package com.example.library.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import com.example.library.dto.BookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.PageResponse;
import com.example.library.service.BookService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

/** REST API for books: CRUD, search with pagination/sorting, and cover image upload. */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /**
     * Example: GET /api/books?title=the&amp;categoryId=2&amp;page=0&amp;size=5&amp;sortBy=price&amp;direction=desc
     */
    @Operation(summary = "Get books")
    @GetMapping
    public PageResponse<BookResponse> getBooks(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Long authorId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "title") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        return bookService.findBooks(title, authorId, categoryId, page, size, sortBy, direction);
    }

    @Operation(summary = "Get book")
    @GetMapping("/{id}")
    public BookResponse getBook(@PathVariable Long id) {
        return bookService.findById(id);
    }

    /** Example: GET /api/books/published-between?from=1940&amp;to=1960 */
    @Operation(summary = "Get books published between")
    @GetMapping("/published-between")
    public List<BookResponse> getBooksPublishedBetween(@RequestParam("from") int fromYear,
                                                       @RequestParam("to") int toYear) {
        return bookService.findPublishedBetween(fromYear, toYear);
    }

    /** Example: GET /api/books/price-range?min=10&amp;max=30 */
    @Operation(summary = "Get books by price range")
    @GetMapping("/price-range")
    public List<BookResponse> getBooksByPriceRange(@RequestParam("min") BigDecimal minPrice,
                                                   @RequestParam("max") BigDecimal maxPrice) {
        return bookService.findByPriceRange(minPrice, maxPrice);
    }

    @Operation(summary = "Get latest books")
    @GetMapping("/latest")
    public List<BookResponse> getLatestBooks(@RequestParam(defaultValue = "5") @Min(1) @Max(50) int limit) {
        return bookService.findLatest(limit);
    }

    /** Create a book from a JSON body. */
    @Operation(summary = "Create book", security = @SecurityRequirement(name = "basicAuth"))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BookResponse> createBook(@Valid @RequestBody BookRequest request) {
        BookResponse created = bookService.create(request, null);
        return ResponseEntity.created(locationOf(created.id())).body(created);
    }

    /** Create a book from a multipart/form-data form, optionally uploading its cover image in the same request. */
    @Operation(summary = "Create book with cover", security = @SecurityRequirement(name = "basicAuth"))
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BookResponse> createBookWithCover(
            @Valid @ModelAttribute BookRequest request,
            @RequestParam(value = "cover", required = false) MultipartFile cover) {
        BookResponse created = bookService.create(request, cover);
        return ResponseEntity.created(locationOf(created.id())).body(created);
    }

    @Operation(summary = "Update book", security = @SecurityRequirement(name = "basicAuth"))
    @PutMapping("/{id}")
    public BookResponse updateBook(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request, null);
    }

    @Operation(summary = "Delete book", security = @SecurityRequirement(name = "basicAuth"))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBook(@PathVariable Long id) {
        bookService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Upload or replace the cover image: multipart/form-data with a "file" part. */
    @Operation(summary = "Upload cover", security = @SecurityRequirement(name = "basicAuth"))
    @PostMapping(value = "/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BookResponse uploadCover(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return bookService.uploadCover(id, file);
    }

    /** Download / display the stored cover image. */
    @Operation(summary = "Get cover")
    @GetMapping("/{id}/cover")
    public ResponseEntity<Resource> getCover(@PathVariable Long id) {
        Resource cover = bookService.loadCover(id);
        MediaType mediaType = MediaTypeFactory.getMediaType(cover).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(cover.getFilename()).build().toString())
                .body(cover);
    }

    @Operation(summary = "Delete cover", security = @SecurityRequirement(name = "basicAuth"))
    @DeleteMapping("/{id}/cover")
    public ResponseEntity<Void> deleteCover(@PathVariable Long id) {
        bookService.removeCover(id);
        return ResponseEntity.noContent().build();
    }

    private URI locationOf(Long id) {
        return ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
    }
}
