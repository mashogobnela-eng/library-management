package com.example.library.repository;

import com.example.library.dto.CategoryStatsResponse;
import com.example.library.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    // ------------------------------------------------------------------
    // Method-name (derived) queries
    // ------------------------------------------------------------------

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    // ------------------------------------------------------------------
    // Custom queries (@Query)
    // ------------------------------------------------------------------

    /** Number of books and average book price per category (aggregate JPQL with a DTO projection). */
    @Query("""
            SELECT new com.example.library.dto.CategoryStatsResponse(c.id, c.name, COUNT(b), AVG(b.price))
            FROM Category c LEFT JOIN c.books b
            GROUP BY c.id, c.name
            ORDER BY COUNT(b) DESC, c.name ASC
            """)
    List<CategoryStatsResponse> findCategoryStatistics();
}
