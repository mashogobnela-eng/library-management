package com.example.library.service;

import com.example.library.dto.AuthorRequest;
import com.example.library.dto.AuthorResponse;
import com.example.library.dto.PageResponse;
import com.example.library.entity.Author;
import com.example.library.exception.BadRequestException;
import com.example.library.exception.ConflictException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.AuthorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

@Service
public class AuthorService {

    private static final Logger log = LoggerFactory.getLogger(AuthorService.class);

    /** Fields a client may sort the author list by. */
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "firstName", "lastName", "email", "birthYear", "nationality");

    private final AuthorRepository authorRepository;

    public AuthorService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /** Paginated, sorted list of authors, optionally filtered by first/last name. */
    @Transactional(readOnly = true)
    public PageResponse<AuthorResponse> findAuthors(String name, int page, int size, String sortBy, String direction) {
        Pageable pageable = buildPageable(page, size, sortBy, direction);
        Page<Author> authors = StringUtils.hasText(name)
                ? authorRepository.findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
                        name.trim(), name.trim(), pageable)
                : authorRepository.findAll(pageable);
        log.debug("Authors listed: page={}, size={}, total={}", page, size, authors.getTotalElements());
        return PageResponse.from(authors.map(AuthorResponse::from));
    }

    /** All authors sorted by name (used to fill the author drop-down in the web form). */
    @Transactional(readOnly = true)
    public List<AuthorResponse> findAllSortedByName() {
        return authorRepository.findAll(Sort.by("lastName", "firstName")).stream()
                .map(AuthorResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AuthorResponse findById(Long id) {
        log.debug("Author read: id={}", id);
        return AuthorResponse.from(getAuthorOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<AuthorResponse> findProlificAuthors(int minBooks) {
        return authorRepository.findProlificAuthors(minBooks).stream()
                .map(AuthorResponse::from)
                .toList();
    }

    // ------------------------------------------------------------------
    // Commands (modify data -> @Transactional)
    // ------------------------------------------------------------------

    @Transactional
    public AuthorResponse create(AuthorRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (authorRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("error.author.email.exists", email);
        }
        Author author = new Author();
        applyRequest(author, request);
        Author saved = authorRepository.save(author);
        log.info("Author created: id={}", saved.getId());
        return AuthorResponse.from(saved);
    }

    @Transactional
    public AuthorResponse update(Long id, AuthorRequest request) {
        Author author = getAuthorOrThrow(id);
        String email = normalizeEmail(request.getEmail());
        if (authorRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictException("error.author.email.exists", email);
        }
        applyRequest(author, request);
        Author saved = authorRepository.save(author);
        log.info("Author updated: id={}", id);
        return AuthorResponse.from(saved);
    }

    /** An author can only be deleted once none of their books are left in the library. */
    @Transactional
    public void delete(Long id) {
        Author author = getAuthorOrThrow(id);
        int bookCount = author.getBooks().size();
        if (bookCount > 0) {
            throw new ConflictException("error.author.hasBooks", author.getFullName(), bookCount);
        }
        authorRepository.delete(author);
        log.info("Author deleted: id={}", id);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Author getAuthorOrThrow(Long id) {
        return authorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("error.author.notFound", id));
    }

    private void applyRequest(Author author, AuthorRequest request) {
        author.setFirstName(request.getFirstName().trim());
        author.setLastName(request.getLastName().trim());
        author.setEmail(normalizeEmail(request.getEmail()));
        author.setBirthYear(request.getBirthYear());
        author.setNationality(request.getNationality());
        author.setBiography(request.getBiography());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private Pageable buildPageable(int page, int size, String sortBy, String direction) {
        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new BadRequestException("error.sort.field", sortBy, new TreeSet<>(SORTABLE_FIELDS));
        }
        Sort.Direction sortDirection = Sort.Direction.fromOptionalString(direction)
                .orElseThrow(() -> new BadRequestException("error.sort.direction"));
        Sort sort = Sort.by(sortDirection, sortBy).and(Sort.by(Sort.Direction.ASC, "id"));
        return PageRequest.of(page, size, sort);
    }
}
