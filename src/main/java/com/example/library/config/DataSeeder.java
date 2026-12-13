package com.example.library.config;

import com.example.library.entity.Author;
import com.example.library.entity.Book;
import com.example.library.entity.Category;
import com.example.library.repository.AuthorRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/** Fills an empty database with demo data so the API and the pages have something to show. */
@Configuration
public class DataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Bean
    @ConditionalOnProperty(name = "app.seed-data", havingValue = "true", matchIfMissing = true)
    public CommandLineRunner seedDatabase(CategoryRepository categoryRepository,
                                          AuthorRepository authorRepository,
                                          BookRepository bookRepository) {
        return args -> {
            if (authorRepository.count() > 0) {
                log.info("Database already contains data; skipping demo data");
                return;
            }

            Category classics = new Category("Classics", "Influential works that have stood the test of time");
            Category fantasy = new Category("Fantasy", "Magic, myths and invented worlds");
            Category history = new Category("History", "The human past and how it shaped us");
            Category mystery = new Category("Mystery", "Crime, detectives and puzzles");
            Category programming = new Category("Programming", "Software development and craftsmanship");
            Category science = new Category("Science", "Non-fiction about science and humanity");
            Category sciFi = new Category("Science Fiction", "Futures, robots and space");
            categoryRepository.saveAll(List.of(classics, fantasy, history, mystery, programming, science, sciFi));

            Author orwell = new Author("George", "Orwell", "george.orwell@example.com", 1903, "British",
                    "English novelist and essayist known for his critiques of totalitarianism.");
            Author tolkien = new Author("J.R.R.", "Tolkien", "jrr.tolkien@example.com", 1892, "British",
                    "Writer and philologist, author of Middle-earth stories.");
            Author asimov = new Author("Isaac", "Asimov", "isaac.asimov@example.com", 1920, "American",
                    "Prolific science fiction writer and biochemistry professor.");
            Author christie = new Author("Agatha", "Christie", "agatha.christie@example.com", 1890, "British",
                    "Best-selling author of detective novels.");
            Author harari = new Author("Yuval Noah", "Harari", "yuval.harari@example.com", 1976, "Israeli",
                    "Historian and author of popular books on human history.");
            Author martin = new Author("Robert C.", "Martin", "robert.martin@example.com", 1952, "American",
                    "Software engineer and author on clean code and software design.");
            Author bloch = new Author("Joshua", "Bloch", "joshua.bloch@example.com", 1961, "American",
                    "Software engineer who led the design of many Java platform features.");
            authorRepository.saveAll(List.of(orwell, tolkien, asimov, christie, harari, martin, bloch));

            bookRepository.saveAll(List.of(
                    book("Nineteen Eighty-Four", "9780451524935", 1949, "9.99", 328,
                            "A dystopian novel about surveillance and totalitarian rule.", orwell, classics, sciFi),
                    book("Animal Farm", "9780451526342", 1945, "7.49", 140,
                            "A satirical allegory of a farm run by animals.", orwell, classics),
                    book("The Hobbit", "9780547928227", 1937, "12.99", 300,
                            "Bilbo Baggins sets out on an unexpected journey.", tolkien, fantasy, classics),
                    book("The Fellowship of the Ring", "9780547928210", 1954, "14.99", 432,
                            "The first part of The Lord of the Rings.", tolkien, fantasy),
                    book("Foundation", "9780553293357", 1951, "8.99", 255,
                            "A mathematician predicts the fall of a galactic empire.", asimov, sciFi),
                    book("I, Robot", "9780553382563", 1950, "10.50", 224,
                            "Short stories built around the Three Laws of Robotics.", asimov, sciFi),
                    book("Murder on the Orient Express", "9780062693662", 1934, "11.25", 256,
                            "Hercule Poirot investigates a murder on a snowbound train.", christie, mystery, classics),
                    book("And Then There Were None", "9780062073488", 1939, "9.75", 272,
                            "Ten strangers on an island are killed one by one.", christie, mystery),
                    book("Sapiens", "9780062316097", 2011, "18.99", 464,
                            "A brief history of humankind.", harari, history, science),
                    book("Homo Deus", "9780062464316", 2015, "17.49", 448,
                            "A brief history of tomorrow.", harari, science),
                    book("Clean Code", "9780132350884", 2008, "39.99", 464,
                            "A handbook of agile software craftsmanship.", martin, programming),
                    book("Clean Architecture", "9780134494166", 2017, "34.99", 432,
                            "A craftsman's guide to software structure and design.", martin, programming),
                    book("Effective Java", "9780134685991", 2018, "44.99", 412,
                            "Best practices for the Java platform.", bloch, programming)));

            log.info("Inserted demo data: 7 categories, 7 authors, 13 books");
        };
    }

    private static Book book(String title, String isbn, int year, String price, int pages, String description,
                             Author author, Category... categories) {
        Book book = new Book();
        book.setTitle(title);
        book.setIsbn(isbn);
        book.setPublicationYear(year);
        book.setPrice(new BigDecimal(price));
        book.setPageCount(pages);
        book.setDescription(description);
        book.setAuthor(author);
        book.getCategories().addAll(Arrays.asList(categories));
        return book;
    }
}
