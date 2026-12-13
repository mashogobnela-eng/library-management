package com.example.library.controller;

import com.example.library.dto.BookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.exception.BadRequestException;
import com.example.library.exception.ConflictException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.service.AuthorService;
import com.example.library.service.BookService;
import com.example.library.service.CategoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Server-rendered (Thymeleaf) pages: a paginated/sortable book list and an HTML form
 * with enctype="multipart/form-data" that binds to {@link BookRequest} via @ModelAttribute.
 */
@Controller
@RequestMapping("/books")
public class BookWebController {

    private final BookService bookService;
    private final AuthorService authorService;
    private final CategoryService categoryService;

    public BookWebController(BookService bookService, AuthorService authorService, CategoryService categoryService) {
        this.bookService = bookService;
        this.authorService = authorService;
        this.categoryService = categoryService;
    }

    @GetMapping
    public String listBooks(@RequestParam(required = false) String title,
                            @RequestParam(required = false) Long categoryId,
                            @RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "5") @Min(1) @Max(50) int size,
                            @RequestParam(defaultValue = "title") String sortBy,
                            @RequestParam(defaultValue = "asc") String direction,
                            Model model) {
        model.addAttribute("books", bookService.findBooks(title, null, categoryId, page, size, sortBy, direction));
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("title", title);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("size", size);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("direction", direction.toLowerCase());
        model.addAttribute("reverseDirection", "asc".equalsIgnoreCase(direction) ? "desc" : "asc");
        return "books/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("book", new BookRequest());
        prepareForm(model, null);
        return "books/form";
    }

    @PostMapping
    public String createBook(@Valid @ModelAttribute("book") BookRequest book,
                             BindingResult bindingResult,
                             @RequestParam(value = "coverFile", required = false) MultipartFile coverFile,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareForm(model, null);
            return "books/form";
        }
        try {
            BookResponse created = bookService.create(book, coverFile);
            redirectAttributes.addFlashAttribute("successMessage", "Book \"" + created.title() + "\" was added.");
            return "redirect:/books";
        } catch (ConflictException | BadRequestException | ResourceNotFoundException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            prepareForm(model, null);
            return "books/form";
        }
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("book", bookService.getBookForm(id));
        prepareForm(model, id);
        return "books/form";
    }

    @PostMapping("/{id}")
    public String updateBook(@PathVariable Long id,
                             @Valid @ModelAttribute("book") BookRequest book,
                             BindingResult bindingResult,
                             @RequestParam(value = "coverFile", required = false) MultipartFile coverFile,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareForm(model, id);
            return "books/form";
        }
        try {
            BookResponse updated = bookService.update(id, book, coverFile);
            redirectAttributes.addFlashAttribute("successMessage", "Book \"" + updated.title() + "\" was updated.");
            return "redirect:/books";
        } catch (ConflictException | BadRequestException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            prepareForm(model, id);
            return "books/form";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteBook(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        bookService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "Book was deleted.");
        return "redirect:/books";
    }

    /** A missing book on a web page sends the user back to the list with a message (instead of JSON). */
    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(ResourceNotFoundException ex, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/books";
    }

    private void prepareForm(Model model, Long bookId) {
        model.addAttribute("authors", authorService.findAllSortedByName());
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("editMode", bookId != null);
        model.addAttribute("bookId", bookId);
        if (bookId != null) {
            model.addAttribute("currentCoverUrl", bookService.findById(bookId).coverImageUrl());
        }
    }
}
