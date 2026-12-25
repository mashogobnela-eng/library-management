package com.example.library;

import com.example.library.entity.Book;
import com.example.library.repository.BookRepository;
import com.example.library.service.FileStorageService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@WithMockUser
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class LibraryApiIntegrationTest {

    /** The first bytes of a PNG file, enough to pass the image signature check. */
    private static final byte[] PNG_BYTES = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R', 1, 2, 3, 4};

    private final MockMvc mockMvc;
    private final BookRepository bookRepository;
    private final FileStorageService fileStorageService;

    LibraryApiIntegrationTest(MockMvc mockMvc, BookRepository bookRepository, FileStorageService fileStorageService) {
        this.mockMvc = mockMvc;
        this.bookRepository = bookRepository;
        this.fileStorageService = fileStorageService;
    }

    // ------------------------------------------------------------------
    // CRUD + relationships
    // ------------------------------------------------------------------

    @Test
    @WithAnonymousUser
    void anonymousCanReadButNotWrite() throws Exception {
        mockMvc.perform(get("/api/books")).andExpect(status().isOk());
        mockMvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/books/{id}", 1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createsBookWithAuthorAndCategories() throws Exception {
        long categoryId = createCategory(unique("Poetry"));
        long authorId = createAuthor("Rustaveli");
        long bookId = createBook("The Knight in the Panther's Skin", authorId, categoryId, 1200 + 512, "15.00");

        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("The Knight in the Panther's Skin"))
                .andExpect(jsonPath("$.authorId").value(authorId))
                .andExpect(jsonPath("$.categories", hasSize(1)))
                .andExpect(jsonPath("$.categories[0].id").value(categoryId));

        mockMvc.perform(get("/api/authors/{id}", authorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookCount").value(1));
    }

    @Test
    void returns404ForUnknownBook() throws Exception {
        mockMvc.perform(get("/api/books/{id}", 999_999).header("Accept-Language", "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Book not found with id 999999"));
    }

    @Test
    void rejectsDuplicateIsbn() throws Exception {
        long categoryId = createCategory(unique("Drama"));
        long authorId = createAuthor("Duplicate");
        String isbn = randomIsbn();
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("First", isbn, authorId, categoryId, 2000, "10.00")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("Second", isbn, authorId, categoryId, 2001, "11.00")))
                .andExpect(status().isConflict());
    }

    @Test
    void authorWithBooksCannotBeDeleted() throws Exception {
        long categoryId = createCategory(unique("Essays"));
        long authorId = createAuthor("Busy");
        long bookId = createBook("Essay One", authorId, categoryId, 1990, "5.00");

        mockMvc.perform(delete("/api/authors/{id}", authorId))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/books/{id}", bookId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/authors/{id}", authorId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/authors/{id}", authorId)).andExpect(status().isNotFound());
    }

    @Test
    void deletingCategoryKeepsItsBooks() throws Exception {
        long keep = createCategory(unique("Keep"));
        long remove = createCategory(unique("Remove"));
        long authorId = createAuthor("Keeper");
        String body = mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Two Categories","isbn":"%s","publicationYear":2010,"price":12.00,
                                 "authorId":%d,"categoryIds":[%d,%d]}
                                """.formatted(randomIsbn(), authorId, keep, remove)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long bookId = idOf(body);

        mockMvc.perform(delete("/api/categories/{id}", remove)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", hasSize(1)))
                .andExpect(jsonPath("$.categories[0].id").value(keep));
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    @Test
    void invalidBookReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/books").header("Accept-Language", "en").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","isbn":"123","publicationYear":3000,"price":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.isbn").exists())
                .andExpect(jsonPath("$.fieldErrors.publicationYear").exists())
                .andExpect(jsonPath("$.fieldErrors.price").exists())
                .andExpect(jsonPath("$.fieldErrors.authorId").exists())
                .andExpect(jsonPath("$.fieldErrors.categoryIds").exists());

        // A blank ISBN reports only the "required" message, not the format message too
        mockMvc.perform(post("/api/books").header("Accept-Language", "en").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Blank ISBN","isbn":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.isbn").value("ISBN is required"));
    }

    @Test
    void invalidAuthorEmailIsRejected() throws Exception {
        mockMvc.perform(post("/api/authors").header("Accept-Language", "en").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"No","lastName":"Email","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").value("Email must be a valid email address"));
    }

    @Test
    void invalidPagingParametersAreRejected() throws Exception {
        mockMvc.perform(get("/api/books").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.size").exists());
        mockMvc.perform(get("/api/books").param("sortBy", "password"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/books").param("direction", "sideways"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------
    // Pagination & sorting
    // ------------------------------------------------------------------

    @Test
    void listIsPaginatedAndSorted() throws Exception {
        long categoryId = createCategory(unique("Paging"));
        long authorId = createAuthor("Pager");
        createBook("Middle", authorId, categoryId, 2001, "20.00");
        createBook("Cheap", authorId, categoryId, 2002, "10.00");
        createBook("Expensive", authorId, categoryId, 2003, "30.00");

        mockMvc.perform(get("/api/books")
                        .param("authorId", String.valueOf(authorId))
                        .param("page", "0").param("size", "2")
                        .param("sortBy", "price").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].title").value("Expensive"))
                .andExpect(jsonPath("$.content[1].title").value("Middle"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/books")
                        .param("authorId", String.valueOf(authorId))
                        .param("page", "1").param("size", "2")
                        .param("sortBy", "price").param("direction", "desc"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Cheap"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void filtersByTitleAndCategory() throws Exception {
        long categoryA = createCategory(unique("Alpha"));
        long categoryB = createCategory(unique("Beta"));
        long authorId = createAuthor("Filter");
        String marker = UUID.randomUUID().toString().substring(0, 8);
        createBook("Zebra " + marker, authorId, categoryA, 2000, "10.00");
        createBook("Yak " + marker, authorId, categoryB, 2000, "10.00");

        mockMvc.perform(get("/api/books").param("title", marker).param("categoryId", String.valueOf(categoryB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Yak " + marker));
    }

    @Test
    void authorBooksUseDerivedQueries() throws Exception {
        long categoryId = createCategory(unique("Years"));
        long authorId = createAuthor("Chrono");
        createBook("Old", authorId, categoryId, 1950, "10.00");
        createBook("New", authorId, categoryId, 2020, "10.00");

        mockMvc.perform(get("/api/authors/{id}/books", authorId))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Old"));
        mockMvc.perform(get("/api/authors/{id}/books", authorId).param("fromYear", "2000"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("New"));
    }

    // ------------------------------------------------------------------
    // Custom @Query endpoints
    // ------------------------------------------------------------------

    @Test
    void customQueriesReturnExpectedData() throws Exception {
        String categoryName = unique("Stats");
        long categoryId = createCategory(categoryName);
        long authorId = createAuthor("Prolific");
        createBook("Stat One", authorId, categoryId, 1801, "10.00");
        createBook("Stat Two", authorId, categoryId, 1802, "20.00");

        mockMvc.perform(get("/api/categories/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.categoryId == %d)].bookCount".formatted(categoryId)).value(hasItem(2)))
                .andExpect(jsonPath("$[?(@.categoryId == %d)].averagePrice".formatted(categoryId)).value(hasItem(15.0)));

        mockMvc.perform(get("/api/authors/prolific").param("minBooks", "2"))
                .andExpect(jsonPath("$[*].id").value(hasItem((int) authorId)));

        mockMvc.perform(get("/api/books/published-between").param("from", "1801").param("to", "1802"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Stat One"));

        mockMvc.perform(get("/api/books/price-range").param("min", "19.99").param("max", "20.01"))
                .andExpect(jsonPath("$[*].title").value(hasItem("Stat Two")));

        mockMvc.perform(get("/api/books/latest").param("limit", "1"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(notNullValue()));
    }

    // ------------------------------------------------------------------
    // File upload
    // ------------------------------------------------------------------

    @Test
    void uploadedCoverIsStoredOnDiskAndNameSavedInDatabase() throws Exception {
        long categoryId = createCategory(unique("Covers"));
        long authorId = createAuthor("Illustrator");
        long bookId = createBook("With Cover", authorId, categoryId, 2015, "9.00");

        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", PNG_BYTES);
        String body = mockMvc.perform(multipart("/api/books/{id}/cover", bookId).file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImage", endsWith(".png")))
                .andExpect(jsonPath("$.coverImageUrl", containsString("/uploads/")))
                .andReturn().getResponse().getContentAsString();
        String storedName = JsonPath.read(body, "$.coverImage");

        Book saved = bookRepository.findById(bookId).orElseThrow();
        assertThat(saved.getCoverImage()).isEqualTo(storedName);
        Path storedFile = fileStorageService.getUploadDir().resolve(storedName);
        assertThat(Files.readAllBytes(storedFile)).isEqualTo(PNG_BYTES);

        mockMvc.perform(get("/api/books/{id}/cover", bookId))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content().bytes(PNG_BYTES));

        // Replacing the cover removes the old file
        MockMultipartFile replacement = new MockMultipartFile("file", "new.png", "image/png", PNG_BYTES);
        mockMvc.perform(multipart("/api/books/{id}/cover", bookId).file(replacement)).andExpect(status().isOk());
        assertThat(Files.exists(storedFile)).isFalse();

        // Deleting the book removes its current cover file
        String currentName = bookRepository.findById(bookId).orElseThrow().getCoverImage();
        mockMvc.perform(delete("/api/books/{id}", bookId)).andExpect(status().isNoContent());
        assertThat(fileStorageService.exists(currentName)).isFalse();
    }

    @Test
    void nonImageUploadIsRejected() throws Exception {
        long categoryId = createCategory(unique("Docs"));
        long authorId = createAuthor("Texter");
        long bookId = createBook("No Text Covers", authorId, categoryId, 2015, "9.00");

        MockMultipartFile textFile = new MockMultipartFile("file", "cover.png", "image/png",
                "just some text".getBytes());
        mockMvc.perform(multipart("/api/books/{id}/cover", bookId).file(textFile).header("Accept-Language", "en"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only JPEG, PNG, GIF or WEBP images are allowed"));

        assertThat(bookRepository.findById(bookId).orElseThrow().getCoverImage()).isNull();
    }

    @Test
    void restMultipartCreateBindsModelAttributeAndCover() throws Exception {
        long categoryId = createCategory(unique("Multipart"));
        long authorId = createAuthor("Former");

        mockMvc.perform(multipart("/api/books")
                        .file(new MockMultipartFile("cover", "c.png", "image/png", PNG_BYTES))
                        .param("title", "Created With Form")
                        .param("isbn", randomIsbn())
                        .param("publicationYear", "2021")
                        .param("price", "12.50")
                        .param("authorId", String.valueOf(authorId))
                        .param("categoryIds", String.valueOf(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/books/")))
                .andExpect(jsonPath("$.title").value("Created With Form"))
                .andExpect(jsonPath("$.coverImage", endsWith(".png")));
    }

    // ------------------------------------------------------------------
    // Thymeleaf pages
    // ------------------------------------------------------------------

    @Test
    void webListPageRenders() throws Exception {
        long categoryId = createCategory(unique("Web"));
        long authorId = createAuthor("Webster");
        createBook("Rendered In Html", authorId, categoryId, 2019, "19.00");

        mockMvc.perform(get("/books").param("title", "Rendered In Html"))
                .andExpect(status().isOk())
                .andExpect(view().name("books/list"))
                .andExpect(content().string(containsString("Rendered In Html")));

        mockMvc.perform(get("/books/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("multipart/form-data")));
    }

    @Test
    void webFormCreatesBookWithCover() throws Exception {
        long categoryId = createCategory(unique("Form"));
        long authorId = createAuthor("Submitter");
        String isbn = randomIsbn();

        mockMvc.perform(multipart("/books")
                        .file(new MockMultipartFile("coverFile", "c.png", "image/png", PNG_BYTES))
                        .param("title", "From The Html Form")
                        .param("isbn", isbn)
                        .param("publicationYear", "2022")
                        .param("price", "8.00")
                        .param("authorId", String.valueOf(authorId))
                        .param("categoryIds", String.valueOf(categoryId)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"));

        assertThat(bookRepository.existsByIsbn(isbn)).isTrue();
    }

    @Test
    void webFormShowsValidationErrors() throws Exception {
        mockMvc.perform(multipart("/books").param("title", "").param("isbn", "bad"))
                .andExpect(status().isOk())
                .andExpect(view().name("books/form"))
                .andExpect(model().attributeHasFieldErrors("book", "title", "isbn", "authorId"));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private long createCategory(String name) throws Exception {
        String body = mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","description":"Test category"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private long createAuthor(String lastName) throws Exception {
        String email = lastName.toLowerCase() + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Test","lastName":"%s","email":"%s","birthYear":1970}
                                """.formatted(lastName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private long createBook(String title, long authorId, long categoryId, int year, String price) throws Exception {
        String body = mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson(title, randomIsbn(), authorId, categoryId, year, price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private static String bookJson(String title, String isbn, long authorId, long categoryId, int year, String price) {
        return """
                {"title":"%s","isbn":"%s","publicationYear":%d,"price":%s,"pageCount":100,
                 "authorId":%d,"categoryIds":[%d]}
                """.formatted(title, isbn, year, price, authorId, categoryId);
    }

    private static long idOf(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static String randomIsbn() {
        return "978" + String.format("%010d", ThreadLocalRandom.current().nextLong(10_000_000_000L));
    }

    private static String unique(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 6);
    }
}
