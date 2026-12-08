package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.dto.BookDtos;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.BookRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SmartSearchService {

    /** Candidate pool cap: at library scale this is every matching title. */
    private static final int MAX_POOL = 500;

    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final BookService bookService;
    private final SearchRanker ranker;

    public SmartSearchService(BookRepository bookRepository, BookCopyRepository copyRepository,
                              BookService bookService, SearchRanker ranker) {
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.bookService = bookService;
        this.ranker = ranker;
    }

    @Transactional(readOnly = true)
    public BookDtos.SearchResponse search(String query, BookDtos.BookFilter filter, int page, int size) {
        List<String> tokens = ranker.tokenize(query);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        List<String> expanded = ranker.expand(tokens);

        if (tokens.isEmpty()) {
            // No meaningful query: behave like a filtered catalogue browse.
            var browsed = bookService.list(filter, safePage, safeSize);
            List<BookDtos.SearchHit> hits = browsed.content().stream()
                    .map(book -> new BookDtos.SearchHit(book, 0.0, List.of()))
                    .toList();
            return new BookDtos.SearchResponse(hits, browsed.totalElements(), browsed.page(), browsed.size(),
                    browsed.totalPages(), List.of(), List.of());
        }

        List<Book> pool = bookRepository.findAll(bookService.filterSpec(filter, tokens),
                PageRequest.of(0, MAX_POOL, Sort.by("title"))).getContent();

        Map<Long, Long> availability = availabilityFor(pool);
        List<SearchRanker.RankInput> inputs = pool.stream()
                .map(book -> toInput(book, availability.getOrDefault(book.getId(), 0L)))
                .toList();
        List<SearchRanker.Ranked> ranked = ranker.rank(inputs, query, MAX_POOL);

        Map<Long, Book> byId = pool.stream().collect(Collectors.toMap(Book::getId, Function.identity(),
                (a, b) -> a));
        Map<Long, List<String>> terms = ranked.stream()
                .collect(Collectors.toMap(SearchRanker.Ranked::id, SearchRanker.Ranked::matchedTerms,
                        (a, b) -> a));
        Map<Long, Double> scores = ranked.stream()
                .collect(Collectors.toMap(SearchRanker.Ranked::id, SearchRanker.Ranked::score, (a, b) -> a));
        List<Book> ordered = ranked.stream().map(r -> byId.get(r.id())).filter(java.util.Objects::nonNull).toList();

        int from = Math.min(safePage * safeSize, ordered.size());
        int to = Math.min(from + safeSize, ordered.size());
        List<Book> pageBooks = ordered.subList(from, to);
        Map<Long, BookDtos.BookResponse> responses = bookService.toResponses(pageBooks).stream()
                .collect(Collectors.toMap(BookDtos.BookResponse::id, Function.identity()));

        List<BookDtos.SearchHit> hits = new ArrayList<>();
        for (Book book : pageBooks) {
            BookDtos.BookResponse response = responses.get(book.getId());
            if (response != null) {
                hits.add(new BookDtos.SearchHit(response, scores.getOrDefault(book.getId(), 0.0),
                        terms.getOrDefault(book.getId(), List.of())));
            }
        }
        int totalPages = (int) Math.ceil(ordered.size() / (double) safeSize);
        List<String> expandedOnly = expanded.stream().filter(t -> !tokens.contains(t)).toList();
        return new BookDtos.SearchResponse(hits, ordered.size(), safePage, safeSize, totalPages,
                tokens, expandedOnly);
    }

    private Map<Long, Long> availabilityFor(List<Book> books) {
        if (books.isEmpty()) {
            return Map.of();
        }
        List<BookCopy> copies = copyRepository.findByBook_IdIn(books.stream().map(Book::getId).toList());
        Map<Long, Long> counts = new HashMap<>();
        for (BookCopy copy : copies) {
            if (copy.isAvailable()) {
                counts.merge(copy.getBook().getId(), 1L, Long::sum);
            }
        }
        return counts;
    }

    private SearchRanker.RankInput toInput(Book book, long availableCopies) {
        return new SearchRanker.RankInput(book.getId(), book.getTitle(), book.getAuthors(),
                book.getCategory() != null ? book.getCategory().getName() : "",
                trim(book.getDescription()), book.getTags(), book.getAvgRating(), availableCopies);
    }

    private String trim(String text) {
        return text != null && text.length() > 1200 ? text.substring(0, 1200) : text;
    }
}
