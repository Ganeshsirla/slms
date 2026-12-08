package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.Loan;
import com.slms.domain.entity.MemberProfile;
import com.slms.domain.enums.BookStatus;
import com.slms.dto.RecommendationDtos;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.BookRepository;
import com.slms.repository.LoanRepository;
import com.slms.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private static final int HISTORY_LIMIT = 8;
    private static final int RESULT_LIMIT = 5;
    private static final String METHOD =
            "Hybrid: 65% TF-IDF content similarity over title/authors/category/description/tags, "
                    + "35% co-borrowing. Already-borrowed titles excluded; maximum 5 results.";

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final RecommenderCore core;
    private final CurrentUserService currentUserService;

    public RecommendationService(LoanRepository loanRepository, BookRepository bookRepository,
                                 BookCopyRepository copyRepository, RecommenderCore core,
                                 CurrentUserService currentUserService) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.core = core;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public RecommendationDtos.RecommendationResponse forCurrentMember() {
        MemberProfile member = currentUserService.requireMember();
        List<Loan> myLoans = loanRepository.findByMember_IdOrderByIssuedAtDesc(member.getId());
        List<Book> allBooks = bookRepository.findAll();
        Map<Long, Book> byId = allBooks.stream()
                .collect(Collectors.toMap(Book::getId, b -> b, (a, b) -> a));
        Map<Long, Long> borrowCounts = new HashMap<>();
        loanRepository.findAll().forEach(loan ->
                borrowCounts.merge(loan.getBook().getId(), 1L, Long::sum));

        Set<Long> borrowedIds = myLoans.stream().map(l -> l.getBook().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Book> historyBooks = new LinkedHashMap<>();
        for (Loan loan : myLoans) {
            historyBooks.putIfAbsent(loan.getBook().getId(), loan.getBook());
            if (historyBooks.size() >= HISTORY_LIMIT) {
                break;
            }
        }

        if (historyBooks.isEmpty()) {
            // Cold start: no borrowing history, so we cannot personalise honestly.
            List<RecommendationDtos.Recommendation> popular = allBooks.stream()
                    .sorted(Comparator.comparingLong((Book b) -> borrowCounts.getOrDefault(b.getId(), 0L))
                            .reversed()
                            .thenComparing(Comparator.comparingDouble(Book::getAvgRating).reversed()))
                    .limit(RESULT_LIMIT)
                    .map(b -> toRecommendation(b, 0.0, 0.0, 0.0,
                            "Popular with students this term", borrowCounts))
                    .toList();
            return new RecommendationDtos.RecommendationResponse(popular, "POPULARITY (cold start)",
                    "No borrowing history yet, so the system falls back to popular titles rather than "
                            + "pretending to personalise.");
        }

        List<RecommenderCore.Doc> history = historyBooks.values().stream()
                .map(b -> new RecommenderCore.Doc(b.getId(), b.getTitle(), searchableText(b)))
                .toList();
        List<Book> candidates = allBooks.stream()
                .filter(b -> !borrowedIds.contains(b.getId()))
                .toList();
        List<RecommenderCore.Candidate> candidateInputs = candidates.stream()
                .map(b -> new RecommenderCore.Candidate(b.getId(), b.getTitle(), searchableText(b),
                        b.getAvgRating()))
                .toList();

        Map<Long, Long> coBorrow = coBorrowCounts(member.getId(), borrowedIds);
        List<RecommenderCore.Scored> scored = core.recommend(history, candidateInputs, coBorrow, RESULT_LIMIT);

        List<RecommendationDtos.Recommendation> items = new ArrayList<>();
        for (RecommenderCore.Scored result : scored) {
            Book book = byId.get(result.id());
            if (book == null) {
                continue;
            }
            String reason;
            if (result.collaborative() > 0 && result.collaborative() >= result.content()) {
                reason = "Students who borrowed your titles also borrowed this (co-borrow signal "
                        + Math.round(result.collaborative() * 100) + "%)";
            } else if (result.anchorTitle() != null) {
                reason = "Similar to \"" + result.anchorTitle() + "\" which you borrowed (content match "
                        + Math.round(result.content() * 100) + "%)";
            } else {
                reason = "Matches your borrowing history";
            }
            items.add(toRecommendation(book, result.total(), result.content(), result.collaborative(),
                    reason, borrowCounts));
        }
        return new RecommendationDtos.RecommendationResponse(items, "HYBRID", METHOD);
    }

    /**
     * "Students who borrowed this also borrowed..." - built from co-occurrence of
     * loans per member, not from explicit rating data.
     */
    private Map<Long, Long> coBorrowCounts(Long requesterId, Set<Long> borrowedIds) {
        Map<Long, Set<Long>> booksByMember = new HashMap<>();
        for (Loan loan : loanRepository.findAll()) {
            booksByMember.computeIfAbsent(loan.getMember().getId(), k -> new LinkedHashSet<>())
                    .add(loan.getBook().getId());
        }
        Map<Long, Long> counts = new HashMap<>();
        booksByMember.forEach((memberId, bookIds) -> {
            if (memberId.equals(requesterId)) {
                return;
            }
            boolean overlaps = bookIds.stream().anyMatch(borrowedIds::contains);
            if (!overlaps) {
                return;
            }
            for (Long bookId : bookIds) {
                if (!borrowedIds.contains(bookId)) {
                    counts.merge(bookId, 1L, Long::sum);
                }
            }
        });
        return counts;
    }

    private RecommendationDtos.Recommendation toRecommendation(Book book, double score, double content,
                                                                double collaborative, String reason,
                                                                Map<Long, Long> borrowCounts) {
        long available = copyRepository.countByBook_IdAndStatus(book.getId(), BookStatus.AVAILABLE);
        return new RecommendationDtos.Recommendation(book.getId(), book.getTitle(), book.getAuthors(),
                book.getCoverUrl(), book.getCategory() != null ? book.getCategory().getName() : null,
                round(score), round(content), round(collaborative), reason, available, book.getAvgRating());
    }

    private String searchableText(Book book) {
        String description = book.getDescription() == null ? "" : book.getDescription();
        if (description.length() > 1500) {
            description = description.substring(0, 1500);
        }
        return String.join(" ", book.getTitle(), nullSafe(book.getSubtitle()), nullSafe(book.getAuthors()),
                book.getCategory() != null ? book.getCategory().getName() : "",
                nullSafe(book.getTags()), description);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    /** Availability snapshot for a single recommendation card. */
    @Transactional(readOnly = true)
    public long availableCopies(Long bookId) {
        List<BookCopy> copies = copyRepository.findByBook_IdAndStatus(bookId, BookStatus.AVAILABLE);
        return copies.size();
    }
}
