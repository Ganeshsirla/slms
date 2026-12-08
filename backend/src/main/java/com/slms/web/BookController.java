package com.slms.web;

import com.slms.dto.BookDtos;
import com.slms.dto.CommonDtos;
import com.slms.service.BookService;
import com.slms.service.CopyService;
import com.slms.service.IsbnLookupService;
import com.slms.service.SmartSearchService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/books")
@Tag(name = "Catalogue")
public class BookController {

    private final BookService bookService;
    private final CopyService copyService;
    private final SmartSearchService searchService;
    private final IsbnLookupService isbnLookupService;

    public BookController(BookService bookService, CopyService copyService,
                          SmartSearchService searchService, IsbnLookupService isbnLookupService) {
        this.bookService = bookService;
        this.copyService = copyService;
        this.searchService = searchService;
        this.isbnLookupService = isbnLookupService;
    }

    /**
     * Catalogue browse. When q is present this delegates to the smart search so
     * the public landing page and the librarian console share one ranking.
     */
    @GetMapping
    public BookDtos.SearchResponse list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String author,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(defaultValue = "title") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        BookDtos.BookFilter filter = new BookDtos.BookFilter(categoryId, author, language, yearFrom, yearTo,
                availableOnly, sort);
        if (q != null && !q.isBlank()) {
            return searchService.search(q, filter, page, size);
        }
        CommonDtos.PageResponse<BookDtos.BookResponse> browsed = bookService.list(filter, page, size);
        return new BookDtos.SearchResponse(
                browsed.content().stream().map(b -> new BookDtos.SearchHit(b, 0.0, List.of())).toList(),
                browsed.totalElements(), browsed.page(), browsed.size(), browsed.totalPages(), List.of(), List.of());
    }

    @GetMapping("/search")
    public BookDtos.SearchResponse search(
            @RequestParam String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String author,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(defaultValue = "title") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return searchService.search(q, new BookDtos.BookFilter(categoryId, author, language, yearFrom, yearTo,
                availableOnly, sort), page, size);
    }

    @GetMapping("/{id}")
    public BookDtos.BookResponse get(@PathVariable Long id) {
        return bookService.get(id);
    }

    @GetMapping("/{id}/copies")
    public List<BookDtos.CopyResponse> copies(@PathVariable Long id) {
        return copyService.listForBook(id);
    }

    @GetMapping("/isbn/{isbn}")
    public BookDtos.IsbnLookupResponse lookup(@PathVariable String isbn) {
        return isbnLookupService.lookup(isbn);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<BookDtos.BookResponse> create(@Valid @RequestBody BookDtos.BookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public BookDtos.BookResponse update(@PathVariable Long id,
                                        @Valid @RequestBody BookDtos.BookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        bookService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/copies")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<BookDtos.CopyResponse> addCopy(@PathVariable Long id,
                                                         @Valid @RequestBody BookDtos.CopyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(copyService.add(id, request));
    }

    @PutMapping("/copies/{copyId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public BookDtos.CopyResponse updateCopy(@PathVariable Long copyId,
                                            @Valid @RequestBody BookDtos.CopyRequest request) {
        return copyService.update(copyId, request);
    }
}
