package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.Category;
import com.slms.domain.enums.BookStatus;
import com.slms.dto.BookDtos;
import com.slms.dto.CommonDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.BookRepository;
import com.slms.repository.CategoryRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class BookService {

    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final CategoryRepository categoryRepository;
    private final AuditService auditService;

    public BookService(BookRepository bookRepository, BookCopyRepository copyRepository,
                       CategoryRepository categoryRepository, AuditService auditService) {
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.categoryRepository = categoryRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<BookDtos.BookResponse> list(BookDtos.BookFilter filter, int page, int size) {
        Page<Book> result = bookRepository.findAll(filterSpec(filter, List.of()),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sortBy(filter.sort())));
        return CommonDtos.PageResponse.of(result,
                b -> Mappers.book(b, copyRepository.countByBook_Id(b.getId()),
                        copyRepository.countByBook_IdAndStatus(b.getId(), BookStatus.AVAILABLE)));
    }

    /** Batched copy counts: one query per page instead of two per book. */
    @Transactional(readOnly = true)
    public List<BookDtos.BookResponse> toResponses(List<Book> books) {
        if (books.isEmpty()) {
            return List.of();
        }
        List<Long> ids = books.stream().map(Book::getId).toList();
        Map<Long, List<BookCopy>> copiesByBook = copyRepository.findByBook_IdIn(ids).stream()
                .collect(Collectors.groupingBy(c -> c.getBook().getId()));
        List<BookDtos.BookResponse> out = new ArrayList<>(books.size());
        for (Book book : books) {
            List<BookCopy> copies = copiesByBook.getOrDefault(book.getId(), List.of());
            long available = copies.stream().filter(BookCopy::isAvailable).count();
            out.add(Mappers.book(book, copies.size(), available));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public BookDtos.BookResponse get(Long id) {
        Book book = requireBook(id);
        return Mappers.book(book, copyRepository.countByBook_Id(id),
                copyRepository.countByBook_IdAndStatus(id, BookStatus.AVAILABLE));
    }

    public Book requireBook(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> ApiException.notFound("Book not found"));
    }

    @Transactional
    public BookDtos.BookResponse create(BookDtos.BookRequest request) {
        Book book = new Book();
        apply(book, request);
        Book saved = bookRepository.save(book);
        auditService.record("BOOK_CREATED", "Book", saved.getId(), null, Map.of("title", saved.getTitle()));
        return Mappers.book(saved, 0, 0);
    }

    @Transactional
    public BookDtos.BookResponse update(Long id, BookDtos.BookRequest request) {
        Book book = requireBook(id);
        Map<String, Object> before = Map.of("title", book.getTitle(), "isbn13",
                book.getIsbn13() == null ? "" : book.getIsbn13());
        apply(book, request);
        Book saved = bookRepository.save(book);
        auditService.record("BOOK_UPDATED", "Book", id, before, Map.of("title", saved.getTitle()));
        return Mappers.book(saved, copyRepository.countByBook_Id(id),
                copyRepository.countByBook_IdAndStatus(id, BookStatus.AVAILABLE));
    }

    @Transactional
    public void delete(Long id) {
        Book book = requireBook(id);
        long copies = copyRepository.countByBook_Id(id);
        if (copies > 0) {
            throw ApiException.conflict("This title still has " + copies
                    + " physical copies. Withdraw the copies before deleting the title.");
        }
        bookRepository.delete(book);
        auditService.record("BOOK_DELETED", "Book", id, Map.of("title", book.getTitle()), null);
    }

    @Transactional(readOnly = true)
    public List<BookDtos.CategoryResponse> categories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(c -> Mappers.category(c, bookRepository.countByCategory_Id(c.getId())))
                .toList();
    }

    @Transactional
    public BookDtos.CategoryResponse createCategory(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw ApiException.badRequest("Category name is required");
        }
        categoryRepository.findByNameIgnoreCase(trimmed).ifPresent(c -> {
            throw ApiException.conflict("Category already exists");
        });
        Category saved = categoryRepository.save(new Category(trimmed));
        return Mappers.category(saved, 0);
    }

    private void apply(Book book, BookDtos.BookRequest request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> ApiException.badRequest("Choose an existing category"));
        String isbn = normaliseIsbn(request.isbn13());
        if (isbn != null) {
            bookRepository.findByIsbn13(isbn)
                    .filter(other -> !other.getId().equals(book.getId()))
                    .ifPresent(other -> {
                        throw ApiException.conflict("Another title already uses ISBN " + isbn);
                    });
        }
        book.setIsbn13(isbn);
        book.setTitle(request.title().trim());
        book.setSubtitle(request.subtitle());
        book.setAuthors(request.authors().trim());
        book.setPublisher(request.publisher());
        book.setPublishYear(request.publishYear());
        book.setLanguage(request.language() == null || request.language().isBlank()
                ? "English" : request.language().trim());
        book.setPages(request.pages());
        book.setCategory(category);
        book.setDescription(request.description());
        book.setCoverUrl(request.coverUrl());
        book.setTags(request.tags());
        if (book.getCreatedAt() == null) {
            book.setCreatedAt(LocalDateTime.now());
        }
    }

    public static String normaliseIsbn(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.replaceAll("[^0-9Xx]", "").toUpperCase();
    }

    /**
     * Filter specification. SqlSearchService adds its own token predicates to
     * this same specification, so filters and smart search stay consistent.
     */
    public Specification<Book> filterSpec(BookDtos.BookFilter filter, Collection<String> tokens) {
        BookDtos.BookFilter safe = filter == null
                ? new BookDtos.BookFilter(null, null, null, null, null, null, null) : filter;
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (safe.categoryId() != null) {
                predicates.add(cb.equal(root.get("category").get("id"), safe.categoryId()));
            }
            if (safe.author() != null && !safe.author().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("authors")),
                        "%" + safe.author().trim().toLowerCase() + "%"));
            }
            if (safe.language() != null && !safe.language().isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("language")), safe.language().trim().toLowerCase()));
            }
            if (safe.yearFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("publishYear"), safe.yearFrom()));
            }
            if (safe.yearTo() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("publishYear"), safe.yearTo()));
            }
            if (Boolean.TRUE.equals(safe.availableOnly())) {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<BookCopy> copy = sub.from(BookCopy.class);
                sub.select(cb.count(copy)).where(
                        cb.equal(copy.get("book"), root),
                        cb.equal(copy.get("status"), BookStatus.AVAILABLE));
                predicates.add(cb.greaterThan(sub, 0L));
            }
            if (tokens != null && !tokens.isEmpty()) {
                List<Predicate> anyToken = tokens.stream().map(token -> {
                    String like = "%" + token.toLowerCase() + "%";
                    return cb.or(
                            cb.like(cb.lower(root.get("title")), like),
                            cb.like(cb.lower(root.get("authors")), like),
                            cb.like(cb.lower(cb.coalesce(root.get("tags"), "")), like));
                }).toList();
                predicates.add(cb.or(anyToken.toArray(new Predicate[0])));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Sort sortBy(String sort) {
        String key = sort == null ? "title" : sort.toLowerCase();
        return switch (key) {
            case "rating" -> Sort.by(Sort.Direction.DESC, "avgRating").and(Sort.by("title"));
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt");
            case "year" -> Sort.by(Sort.Direction.DESC, "publishYear");
            case "popular" -> Sort.by(Sort.Direction.DESC, "ratingCount");
            default -> Sort.by(Sort.Direction.ASC, "title");
        };
    }

    @Transactional(readOnly = true)
    public Map<Long, long[]> copyAvailabilityFor(Stream<Book> books) {
        Map<Long, long[]> counts = new HashMap<>();
        books.forEach(b -> counts.put(b.getId(), new long[]{
                copyRepository.countByBook_Id(b.getId()),
                copyRepository.countByBook_IdAndStatus(b.getId(), BookStatus.AVAILABLE)}));
        return counts;
    }
}
