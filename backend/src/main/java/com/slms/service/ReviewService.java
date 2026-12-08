package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.Review;
import com.slms.domain.enums.LoanStatus;
import com.slms.dto.BookDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.BookRepository;
import com.slms.repository.LoanRepository;
import com.slms.repository.ReviewRepository;
import com.slms.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public ReviewService(ReviewRepository reviewRepository, BookRepository bookRepository,
                         LoanRepository loanRepository, CurrentUserService currentUserService,
                         AuditService auditService) {
        this.reviewRepository = reviewRepository;
        this.bookRepository = bookRepository;
        this.loanRepository = loanRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BookDtos.ReviewResponse> forBook(Long bookId) {
        return reviewRepository.findByBook_IdOrderByCreatedAtDesc(bookId).stream()
                .map(Mappers::review)
                .toList();
    }

    /**
     * Only members who have returned the title may review it - otherwise the
     * average rating is just noise. A second submission updates the first.
     */
    @Transactional
    public BookDtos.ReviewResponse submit(Long bookId, BookDtos.ReviewRequest request) {
        MemberProfile member = currentUserService.requireMember();
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Book not found"));
        boolean hasReturned = loanRepository.existsByMember_IdAndBook_IdAndStatusIn(member.getId(), bookId,
                List.of(LoanStatus.RETURNED));
        if (!hasReturned) {
            throw ApiException.forbidden("You can review a title after you have borrowed and returned it");
        }
        Review review = reviewRepository.findByBook_IdAndMember_Id(bookId, member.getId())
                .orElseGet(() -> {
                    Review fresh = new Review();
                    fresh.setBook(book);
                    fresh.setMember(member);
                    fresh.setCreatedAt(LocalDateTime.now());
                    return fresh;
                });
        boolean isNew = review.getId() == null;
        review.setRating(request.rating());
        review.setComment(request.comment());
        Review saved = reviewRepository.save(review);

        double average = reviewRepository.averageRating(bookId);
        book.setAvgRating(average);
        book.setRatingCount((int) reviewRepository.countByBook_Id(bookId));
        bookRepository.save(book);

        auditService.record(isNew ? "REVIEW_ADDED" : "REVIEW_UPDATED", "Review", saved.getId(),
                null, Map.of("bookId", bookId, "rating", request.rating()));
        return Mappers.review(saved);
    }
}
