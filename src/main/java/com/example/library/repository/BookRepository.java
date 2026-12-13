package com.example.library.repository;

import com.example.library.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    // ------------------------------------------------------------------
    // Method-name (derived) queries
    // ------------------------------------------------------------------

    /** All books of one author, paged and sorted. */
    Page<Book> findByAuthorId(Long authorId, Pageable pageable);

    /** Books of one author published in or after the given year (findBy...And...). */
    Page<Book> findByAuthorIdAndPublicationYearGreaterThanEqual(Long authorId, Integer year, Pageable pageable);

    /** Books published between two years (inclusive). */
    List<Book> findByPublicationYearBetween(Integer fromYear, Integer toYear, Sort sort);

    boolean existsByIsbn(String isbn);

    boolean existsByIsbnAndIdNot(String isbn, Long id);

    // ------------------------------------------------------------------
    // Custom queries (@Query)
    // ------------------------------------------------------------------

    /**
     * Main search used by the list endpoint: optional title text, author and category filters,
     * combined with server-side pagination and sorting from the Pageable.
     */
    @Query("""
            SELECT b FROM Book b
            WHERE LOWER(b.title) LIKE LOWER(CONCAT('%', :title, '%'))
              AND (:authorId IS NULL OR b.author.id = :authorId)
              AND (:categoryId IS NULL OR EXISTS (
                    SELECT c FROM Category c
                    WHERE c.id = :categoryId AND c MEMBER OF b.categories))
            """)
    Page<Book> search(@Param("title") String title,
                      @Param("authorId") Long authorId,
                      @Param("categoryId") Long categoryId,
                      Pageable pageable);

    /** Books whose price is inside a range (JPQL). */
    @Query("SELECT b FROM Book b WHERE b.price BETWEEN :minPrice AND :maxPrice")
    List<Book> findByPriceRange(@Param("minPrice") BigDecimal minPrice,
                                @Param("maxPrice") BigDecimal maxPrice,
                                Sort sort);

    /** The most recently added books (native SQL). */
    @Query(value = "SELECT * FROM books ORDER BY created_at DESC, id DESC LIMIT :limit", nativeQuery = true)
    List<Book> findLatest(@Param("limit") int limit);
}
