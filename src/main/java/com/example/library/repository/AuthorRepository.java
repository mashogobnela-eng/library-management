package com.example.library.repository;

import com.example.library.entity.Author;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuthorRepository extends JpaRepository<Author, Long> {

    // ------------------------------------------------------------------
    // Method-name (derived) queries
    // ------------------------------------------------------------------

    /** Search authors whose first or last name contains the text (findBy...Or...). */
    Page<Author> findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
            String firstName, String lastName, Pageable pageable);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    // ------------------------------------------------------------------
    // Custom queries (@Query)
    // ------------------------------------------------------------------

    /** Authors who have written at least {@code minBooks} books. */
    @Query("""
            SELECT a FROM Author a
            WHERE SIZE(a.books) >= :minBooks
            ORDER BY SIZE(a.books) DESC, a.lastName ASC
            """)
    List<Author> findProlificAuthors(@Param("minBooks") int minBooks);
}
