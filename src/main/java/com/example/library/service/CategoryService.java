package com.example.library.service;

import com.example.library.dto.CategoryRequest;
import com.example.library.dto.CategoryResponse;
import com.example.library.dto.CategoryStatsResponse;
import com.example.library.entity.Book;
import com.example.library.entity.Category;
import com.example.library.exception.ConflictException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.CategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        log.debug("Category read: id={}", id);
        return CategoryResponse.from(getCategoryOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<CategoryStatsResponse> getStatistics() {
        return categoryRepository.findCategoryStatistics();
    }

    // ------------------------------------------------------------------
    // Commands (modify data -> @Transactional)
    // ------------------------------------------------------------------

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("error.category.name.exists", name);
        }
        Category saved = categoryRepository.save(new Category(name, request.getDescription()));
        log.info("Category created: id={}", saved.getId());
        return CategoryResponse.from(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getCategoryOrThrow(id);
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("error.category.name.exists", name);
        }
        category.setName(name);
        category.setDescription(request.getDescription());
        Category saved = categoryRepository.save(category);
        log.info("Category updated: id={}", id);
        return CategoryResponse.from(saved);
    }

    /** Removes the category from all its books (join table rows), then deletes it. Books are kept. */
    @Transactional
    public void delete(Long id) {
        Category category = getCategoryOrThrow(id);
        for (Book book : category.getBooks()) {
            book.getCategories().remove(category);
        }
        category.getBooks().clear();
        categoryRepository.delete(category);
        log.info("Category deleted: id={}", id);
    }

    private Category getCategoryOrThrow(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("error.category.notFound", id));
    }
}
