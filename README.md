# Library Management – Spring Boot Backend

A backend application for a small library. It manages **authors**, **books** and **categories**, and offers:

- a REST API (JSON) with full CRUD,
- server-side **pagination and sorting**, plus search filters,
- **JSR-303 validation** with clear error messages,
- **file upload** of book cover images (stored on disk, file name saved in the database),
- a few server-rendered Thymeleaf pages (book list + add/edit form with `enctype="multipart/form-data"`),
- **HTTP Basic security**, see [Security](#security),
- **logging** to the console and to rolling files, see [Logging](#logging),
- **Georgian and English** messages, see [Localization](#localization-i18n).

**Tech stack:** Java 17 · Spring Boot 4.2 (Spring MVC, Spring Data JPA / Hibernate, Bean Validation, Thymeleaf) · H2 database · Maven · springdoc-openapi (Swagger UI) · JUnit 5 + MockMvc.

---

## How to run

Requirements: **JDK 17 or newer**. Maven does not need to be installed; the included Maven Wrapper downloads it.

```bash
# Windows (PowerShell or Command Prompt)
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

When the log shows `Started LibraryManagementApplication`, open:

| URL | What it is |
|-----|------------|
| http://localhost:8080/ | Landing page with links |
| http://localhost:8080/books | Book list (pagination, sorting, filters) and add/edit form with cover upload |
| http://localhost:8080/swagger-ui.html | Swagger UI: try every REST endpoint, including file upload |
| http://localhost:8080/h2-console | Database console. JDBC URL `jdbc:h2:file:./data/librarydb`, user `sa`, empty password |

On first start the database is filled with demo data (7 categories, 7 authors, 13 books).
The database file is stored in `./data/` and uploaded images in `./uploads/`, so both survive restarts.
Delete those two folders to start over with fresh demo data.

Run the tests:

```bash
.\mvnw.cmd test    # Windows
./mvnw test        # macOS / Linux
```

---

## Data model

```mermaid
erDiagram
    AUTHOR ||--o{ BOOK : writes
    BOOK }o--o{ CATEGORY : "belongs to"
    AUTHOR {
        Long id PK
        String firstName
        String lastName
        String email UK
        Integer birthYear
        String nationality
        String biography
    }
    BOOK {
        Long id PK
        String title
        String isbn UK
        Integer publicationYear
        BigDecimal price
        Integer pageCount
        String description
        String coverImage "uploaded file name"
        Long author_id FK
    }
    CATEGORY {
        Long id PK
        String name UK
        String description
    }
```

| Relationship | Type | Mapping |
|---|---|---|
| Author → Books | one-to-many | `@OneToMany(mappedBy = "author")` in `Author` / `@ManyToOne` + `@JoinColumn(name = "author_id")` in `Book` |
| Book ↔ Categories | many-to-many | `@ManyToMany` + `@JoinTable(name = "book_categories")` in `Book` / `@ManyToMany(mappedBy = "categories")` in `Category` |

Business rules:
- ISBN, author email and category name must be unique (HTTP 409 otherwise).
- An author who still has books cannot be deleted (HTTP 409).
- Deleting a category removes it from its books, but keeps the books.
- Deleting a book (or replacing its cover) also deletes the old image file from disk, after the database transaction commits.

---

## How each requirement is met

| Requirement | Where |
|---|---|
| **Layered architecture** (packages by role) | `controller`, `service`, `repository`, `entity`, plus `dto`, `exception`, `config` under `src/main/java/com/example/library/` |
| **Stereotype annotations** | `@RestController` (`AuthorController`, `BookController`, `CategoryController`), `@Controller` (`BookWebController`), `@Service` (all services), `@Repository` (all repositories), `@Configuration` (`WebConfig`, `DataSeeder`, `OpenApiConfig`) |
| **Constructor injection only** | Every dependency comes in through a constructor; there is no `@Autowired` field anywhere in the project |
| **≥ 3 entities** | `entity/Author.java`, `entity/Book.java`, `entity/Category.java` |
| **≥ 2 relationship types** | `@OneToMany` / `@ManyToOne` (Author–Book) and `@ManyToMany` (Book–Category) |
| **Repositories extend Spring Data** | All three extend `JpaRepository` |
| **≥ 2 method-name queries** | `BookRepository`: `findByAuthorId`, `findByAuthorIdAndPublicationYearGreaterThanEqual`, `findByPublicationYearBetween`, `existsByIsbn`, `existsByIsbnAndIdNot` · `AuthorRepository`: `findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase`, `existsByEmailIgnoreCase`, … · `CategoryRepository`: `existsByNameIgnoreCase`, … |
| **≥ 2 custom `@Query` queries** | `BookRepository.search` (JPQL with optional filters, `EXISTS`/`MEMBER OF` subquery and `Pageable`), `BookRepository.findByPriceRange` (JPQL), `BookRepository.findLatest` (native SQL), `AuthorRepository.findProlificAuthors` (JPQL with `SIZE()`), `CategoryRepository.findCategoryStatistics` (JPQL aggregate `COUNT`/`AVG` with `GROUP BY` and a DTO constructor projection) |
| **`@Transactional` on data-modifying logic** | Every create / update / delete / upload method in `AuthorService`, `BookService` and `CategoryService`; read methods use `@Transactional(readOnly = true)` |
| **`@GetMapping` `@PostMapping` `@PutMapping` `@DeleteMapping`** | All REST controllers |
| **`@PathVariable`** | e.g. `GET /api/books/{id}`, `POST /api/books/{id}/cover` |
| **`@RequestParam`** | Filters, paging and sorting (`title`, `authorId`, `categoryId`, `page`, `size`, `sortBy`, `direction`, …) and the uploaded file (`@RequestParam("file") MultipartFile`) |
| **`@RequestBody` / `@ModelAttribute`** | `@RequestBody` for JSON create/update; `@ModelAttribute` for the multipart REST create (`POST /api/books` as form data) and for the Thymeleaf form in `BookWebController` |
| **JSR-303 validation + `@Valid`** | `dto/BookRequest`, `dto/AuthorRequest`, `dto/CategoryRequest` use `@NotBlank`, `@NotNull`, `@NotEmpty`, `@Size`, `@Min`, `@Max`, `@Email`, `@Pattern`, `@Positive`, `@DecimalMin`, `@Digits`; each incoming object is annotated `@Valid`. Request parameters are validated too (`@Min(0) page`, `@Min(1) @Max(100) size`) |
| **File upload (`MultipartFile`, `multipart/form-data`)** | `POST /api/books/{id}/cover`, `POST /api/books` (multipart), and the HTML form `templates/books/form.html` (`enctype="multipart/form-data"`). `service/FileStorageService` checks the file really is a JPEG/PNG/GIF/WEBP image (by its first bytes), saves it in `./uploads/` under a unique name, and the name is stored in the `books.cover_image` column. Max size 5MB (HTTP 413 above that) |
| **Pagination & sorting (`Pageable`, `Sort`)** | `GET /api/books`, `GET /api/authors`, `GET /api/authors/{id}/books` and the `/books` page build a `PageRequest.of(page, size, Sort.by(direction, sortBy))` and pass the `Pageable` to the repository; responses include `page`, `size`, `totalElements`, `totalPages`, `first`, `last`, `sort` |

---

## REST API

### Books — `/api/books`

| Method | Path | Description |
|---|---|---|
| GET | `/api/books?title=&authorId=&categoryId=&page=0&size=10&sortBy=title&direction=asc` | Paginated, sorted, filtered list. `sortBy` ∈ `id, title, isbn, publicationYear, price, pageCount, createdAt` |
| GET | `/api/books/{id}` | One book |
| GET | `/api/books/published-between?from=1940&to=1960` | Books published in a year range |
| GET | `/api/books/price-range?min=10&max=30` | Books in a price range |
| GET | `/api/books/latest?limit=5` | Most recently added books |
| POST | `/api/books` (JSON) | Create a book (`@RequestBody`) |
| POST | `/api/books` (multipart/form-data) | Create a book from form fields (`@ModelAttribute`) plus an optional `cover` file |
| PUT | `/api/books/{id}` | Update a book |
| DELETE | `/api/books/{id}` | Delete a book and its cover file |
| POST | `/api/books/{id}/cover` (multipart/form-data, part `file`) | Upload or replace the cover image |
| GET | `/api/books/{id}/cover` | Download the cover image |
| DELETE | `/api/books/{id}/cover` | Remove the cover image |

### Authors — `/api/authors`

| Method | Path | Description |
|---|---|---|
| GET | `/api/authors?name=&page=0&size=10&sortBy=lastName&direction=asc` | Paginated list, optional name search |
| GET | `/api/authors/{id}` | One author |
| GET | `/api/authors/{id}/books?fromYear=&page=0&size=10` | An author's books, paginated |
| GET | `/api/authors/prolific?minBooks=2` | Authors with at least N books |
| POST | `/api/authors` | Create |
| PUT | `/api/authors/{id}` | Update |
| DELETE | `/api/authors/{id}` | Delete (only if the author has no books) |

### Categories — `/api/categories`

| Method | Path | Description |
|---|---|---|
| GET | `/api/categories` | All categories, sorted by name |
| GET | `/api/categories/{id}` | One category |
| GET | `/api/categories/statistics` | Book count and average price per category |
| POST | `/api/categories` | Create |
| PUT | `/api/categories/{id}` | Update |
| DELETE | `/api/categories/{id}` | Delete (books are kept) |

### Example requests

```bash
# Create a book (JSON) – author 3 is Isaac Asimov, category 7 is Science Fiction in the demo data
curl -X POST http://localhost:8080/api/books -H "Content-Type: application/json" -d '{
  "title": "The Caves of Steel", "isbn": "9780553293401", "publicationYear": 1954,
  "price": 9.99, "pageCount": 224, "authorId": 3, "categoryIds": [7]
}'

# Upload a cover image for book 1
curl -F "file=@cover.png" http://localhost:8080/api/books/1/cover

# Page 2 of the books, 5 per page, most expensive first
curl "http://localhost:8080/api/books?page=1&size=5&sortBy=price&direction=desc"
```

### Error format

Every error returns the same JSON shape (`exception/GlobalExceptionHandler`). This is the English version
(`Accept-Language: en`); without that header the texts are in Georgian:

```json
{
  "timestamp": "2026-12-13T17:55:12.200Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/books",
  "fieldErrors": {
    "title": "Title is required",
    "isbn": "ISBN must be 10 or 13 characters without dashes, e.g. 9780451524935"
  }
}
```

Status codes: 400 validation / bad parameters / invalid file, 404 not found, 409 duplicate or conflicting data, 413 file too large.

---

## Project structure

```
src/main/java/com/example/library
├── LibraryManagementApplication.java
├── config/       WebConfig (serves /uploads/**), DataSeeder (demo data), OpenApiConfig, SecurityConfig,
│                 LocaleConfig + RequestLocaleResolver (language selection)
├── controller/   AuthorController, BookController, CategoryController (REST), BookWebController (Thymeleaf)
├── service/      AuthorService, BookService, CategoryService, FileStorageService
├── repository/   AuthorRepository, BookRepository, CategoryRepository
├── entity/       Author, Book, Category
├── dto/          *Request (validated input), *Response (output), PageResponse, CategoryStatsResponse
├── logging/      SecurityEventLogger (login events), LogSafe (cleans and masks user input)
└── exception/    LocalizedException and its subclasses, ApiError, GlobalExceptionHandler
src/main/resources
├── application.properties
├── logback-spring.xml        console and file appenders, levels per profile
├── messages.properties       Georgian (primary language and fallback)
├── messages_en.properties    English
├── templates/                index.html, books/list.html, books/form.html
└── static/                   css/style.css
src/test/java/com/example/library
├── LibraryApiIntegrationTest.java   CRUD, validation, pagination, custom queries, file upload, web form
├── LocalizationTest.java            language selection, translated errors, validation and pages
└── LoggingTest.java                 CRUD, security and exception entries; no passwords in the log
```

## Security
HTTP Basic, stateless (so there is no logout endpoint). Users are stored in the database with BCrypt hashes.
GET requests on books, authors and categories, registration and Swagger UI are public; `/api/profile` and all writes need a login.

1. In Swagger UI call `POST /api/auth/register`, e.g. `{"username":"student","password":"password123"}`.
2. Click **Authorize** and enter the same credentials.

## Logging

Spring Boot's built-in logging (SLF4J + Logback), configured in `src/main/resources/logback-spring.xml`.

| Appender | Target | Content | Rolling policy |
|---|---|---|---|
| `CONSOLE` | terminal | everything, coloured | – |
| `FILE` | `logs/library-management.log` | everything | daily and at 10MB, gzipped into `logs/archive/`, 30 days, 500MB in total |
| `ERROR_FILE` | `logs/library-management-error.log` | `ERROR` only, with stack traces | daily and at 10MB, 90 days, 200MB in total |

| Profile | Our code | Libraries | Files |
|---|---|---|---|
| `dev` (default) | `DEBUG` (also reads) | `INFO` | yes |
| `prod` | `INFO` | `WARN` | yes |
| `test` | `DEBUG` | `INFO` | no, console only |

```bash
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=prod"
```

The folder is set by `logging.file.path` in `application.properties`.

| Flow | Example entry |
|---|---|
| CRUD | `INFO  BookService : Book created: id=14, authorId=8, categoryIds=[8], cover=false` |
| Security | `INFO  SecurityEventLogger : Login succeeded: user=student, ip=127.0.0.1` |
| Security | `WARN  SecurityEventLogger : Login failed: user=st***, ip=127.0.0.1, reason=BadCredentialsException` |
| Exceptions | `WARN  GlobalExceptionHandler : POST /api/books -> 409: error.book.isbn.exists` |
| Exceptions | `ERROR GlobalExceptionHandler : File storage error on POST /api/books/1/cover` + stack trace |

Kept out of the log on purpose:
- passwords, password hashes and `Authorization` headers;
- rejected values: a validation error logs only the field names, an exception logs only its message key;
- the full username of a failed login, because people sometimes type their password into that field.

Line breaks in user input are replaced (`LogSafe.clean`), so a request cannot forge log entries.
`logs/` is not committed; `docs/sample-logs/` has the files from a real demo run.

## Localization (i18n)

| Language | File |
|---|---|
| Georgian (`ka`), primary | `messages.properties` |
| English (`en`) | `messages_en.properties` |

The language of a response is chosen in this order (`config/RequestLocaleResolver`):
1. `?lang=en` in the URL,
2. on the web pages, the language picked there earlier (a cookie; the REST API ignores it and stays stateless),
3. the `Accept-Language` header,
4. Georgian.

An unsupported language gives Georgian, and so does a key that is missing from the English file.
Swagger UI has an `Accept-Language` selector on every endpoint.

```bash
curl http://localhost:8080/api/books/999                            # "წიგნი ვერ მოიძებნა, id: 999"
curl -H "Accept-Language: en" http://localhost:8080/api/books/999   # "Book not found with id 999"
curl "http://localhost:8080/api/books/999?lang=en"                  # the same, in English
```

Localized: validation messages, all error responses (`error` and `message`, including 401, 404, 405, 413 and 415),
success messages (registration, add/edit/delete on the web pages) and the web pages themselves.
Data from the database, such as book titles, is not translated.

**Adding a language:** create e.g. `messages_de.properties` and add the locale to `RequestLocaleResolver.SUPPORTED`.

If Georgian looks garbled in IntelliJ IDEA, set *Settings → Editor → File Encodings → Default encoding for
properties files* to **UTF-8**.
