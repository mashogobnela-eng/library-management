package com.example.library.service;

import com.example.library.dto.BookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.PageResponse;
import com.example.library.entity.Author;
import com.example.library.entity.Book;
import com.example.library.entity.Category;
import com.example.library.exception.BadRequestException;
import com.example.library.exception.ConflictException;
import com.example.library.exception.InvalidFileException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.AuthorRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class BookService {

    private static final Logger log = LoggerFactory.getLogger(BookService.class);

    /** Fields a client may sort the book list by. */
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "title", "isbn", "publicationYear", "price", "pageCount", "createdAt");

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final FileStorageService fileStorageService;

    public BookService(BookRepository bookRepository,
                       AuthorRepository authorRepository,
                       CategoryRepository categoryRepository,
                       FileStorageService fileStorageService) {
        this.bookRepository = bookRepository;
        this.authorRepository = authorRepository;
        this.categoryRepository = categoryRepository;
        this.fileStorageService = fileStorageService;
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /** Paginated, sorted and filtered list of books. */
    @Transactional(readOnly = true)
    public PageResponse<BookResponse> findBooks(String title, Long authorId, Long categoryId,
                                                int page, int size, String sortBy, String direction) {
        Pageable pageable = buildPageable(page, size, sortBy, direction);
        String titleFilter = title == null ? "" : title.trim();
        Page<BookResponse> books = bookRepository.search(titleFilter, authorId, categoryId, pageable)
                .map(BookResponse::from);
        log.debug("Books listed: page={}, size={}, total={}", page, size, books.getTotalElements());
        return PageResponse.from(books);
    }

    /** Paginated books of one author, optionally only those published in or after {@code fromYear}. */
    @Transactional(readOnly = true)
    public PageResponse<BookResponse> findBooksByAuthor(Long authorId, Integer fromYear,
                                                        int page, int size, String sortBy, String direction) {
        if (!authorRepository.existsById(authorId)) {
            throw new ResourceNotFoundException("error.author.notFound", authorId);
        }
        Pageable pageable = buildPageable(page, size, sortBy, direction);
        Page<Book> books = fromYear == null
                ? bookRepository.findByAuthorId(authorId, pageable)
                : bookRepository.findByAuthorIdAndPublicationYearGreaterThanEqual(authorId, fromYear, pageable);
        return PageResponse.from(books.map(BookResponse::from));
    }

    @Transactional(readOnly = true)
    public BookResponse findById(Long id) {
        log.debug("Book read: id={}", id);
        return BookResponse.from(getBookOrThrow(id));
    }

    @Transactional(readOnly = true)
    public BookRequest getBookForm(Long id) {
        return BookRequest.fromEntity(getBookOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<BookResponse> findPublishedBetween(int fromYear, int toYear) {
        if (fromYear > toYear) {
            throw new BadRequestException("error.book.yearRange");
        }
        return bookRepository.findByPublicationYearBetween(fromYear, toYear, Sort.by("publicationYear", "title"))
                .stream()
                .map(BookResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> findByPriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("error.book.priceRange");
        }
        return bookRepository.findByPriceRange(minPrice, maxPrice, Sort.by("price", "title"))
                .stream()
                .map(BookResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> findLatest(int limit) {
        return bookRepository.findLatest(limit).stream()
                .map(BookResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Resource loadCover(Long id) {
        Book book = getBookOrThrow(id);
        if (book.getCoverImage() == null) {
            throw new ResourceNotFoundException("error.book.noCover", id);
        }
        return fileStorageService.load(book.getCoverImage());
    }

    // ------------------------------------------------------------------
    // Commands (modify data -> @Transactional)
    // ------------------------------------------------------------------

    /**
     * Creates a book. {@code cover} is optional; when present, the image is stored on disk
     * and its file name is saved in the book's {@code cover_image} column.
     */
    @Transactional
    public BookResponse create(BookRequest request, MultipartFile cover) {
        String isbn = request.getIsbn().trim();
        if (bookRepository.existsByIsbn(isbn)) {
            throw new ConflictException("error.book.isbn.exists", isbn);
        }
        Book book = new Book();
        applyRequest(book, request);
        attachCover(book, cover);
        Book saved = bookRepository.save(book);
        log.info("Book created: id={}, authorId={}, categoryIds={}, cover={}", saved.getId(),
                request.getAuthorId(), request.getCategoryIds(), saved.getCoverImage() != null);
        return BookResponse.from(saved);
    }

    @Transactional
    public BookResponse update(Long id, BookRequest request, MultipartFile cover) {
        Book book = getBookOrThrow(id);
        String isbn = request.getIsbn().trim();
        if (bookRepository.existsByIsbnAndIdNot(isbn, id)) {
            throw new ConflictException("error.book.isbn.exists", isbn);
        }
        applyRequest(book, request);
        attachCover(book, cover);
        Book saved = bookRepository.saveAndFlush(book);
        log.info("Book updated: id={}, authorId={}, categoryIds={}", id, request.getAuthorId(),
                request.getCategoryIds());
        return BookResponse.from(saved);
    }

    /** Uploads (or replaces) the cover image of an existing book. */
    @Transactional
    public BookResponse uploadCover(Long id, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("error.file.empty");
        }
        Book book = getBookOrThrow(id);
        attachCover(book, file);
        Book saved = bookRepository.saveAndFlush(book);
        log.info("Book cover uploaded: id={}, file={}", id, saved.getCoverImage());
        return BookResponse.from(saved);
    }

    @Transactional
    public void removeCover(Long id) {
        Book book = getBookOrThrow(id);
        if (book.getCoverImage() == null) {
            throw new ResourceNotFoundException("error.book.noCover", id);
        }
        fileStorageService.deleteAfterCommit(book.getCoverImage());
        book.setCoverImage(null);
        log.info("Book cover removed: id={}", id);
    }

    @Transactional
    public void delete(Long id) {
        Book book = getBookOrThrow(id);
        String coverImage = book.getCoverImage();
        bookRepository.delete(book);
        fileStorageService.deleteAfterCommit(coverImage);
        log.info("Book deleted: id={}", id);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Book getBookOrThrow(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("error.book.notFound", id));
    }

    private void applyRequest(Book book, BookRequest request) {
        Author author = authorRepository.findById(request.getAuthorId())
                .orElseThrow(() -> new ResourceNotFoundException("error.author.notFound", request.getAuthorId()));
        Set<Category> categories = resolveCategories(request.getCategoryIds());

        book.setTitle(request.getTitle().trim());
        book.setIsbn(request.getIsbn().trim());
        book.setPublicationYear(request.getPublicationYear());
        book.setPrice(request.getPrice());
        book.setPageCount(request.getPageCount());
        book.setDescription(request.getDescription());
        book.setAuthor(author);
        // Book is the owning side of the many-to-many, so updating this set updates the join table.
        book.getCategories().clear();
        book.getCategories().addAll(categories);
    }

    private Set<Category> resolveCategories(Set<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return new HashSet<>();
        }
        List<Category> found = categoryRepository.findAllById(categoryIds);
        if (found.size() != categoryIds.size()) {
            Set<Long> foundIds = found.stream().map(Category::getId).collect(Collectors.toSet());
            Set<Long> missing = new TreeSet<>(categoryIds);
            missing.removeAll(foundIds);
            throw new ResourceNotFoundException("error.categories.notFound", missing);
        }
        return new HashSet<>(found);
    }

    /** Stores a new cover file and swaps it in; the old file is removed only after a successful commit. */
    private void attachCover(Book book, MultipartFile cover) {
        if (cover == null || cover.isEmpty()) {
            return;
        }
        String newFileName = fileStorageService.store(cover);
        fileStorageService.deleteOnRollback(newFileName);
        String oldFileName = book.getCoverImage();
        book.setCoverImage(newFileName);
        fileStorageService.deleteAfterCommit(oldFileName);
    }

    private Pageable buildPageable(int page, int size, String sortBy, String direction) {
        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new BadRequestException("error.sort.field", sortBy, new TreeSet<>(SORTABLE_FIELDS));
        }
        Sort.Direction sortDirection = Sort.Direction.fromOptionalString(direction)
                .orElseThrow(() -> new BadRequestException("error.sort.direction"));
        // Secondary sort on id keeps the order stable between pages.
        Sort sort = Sort.by(sortDirection, sortBy).and(Sort.by(Sort.Direction.ASC, "id"));
        return PageRequest.of(page, size, sort);
    }
}
