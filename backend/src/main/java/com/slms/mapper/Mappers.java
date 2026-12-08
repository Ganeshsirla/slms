package com.slms.mapper;

import com.slms.domain.entity.*;
import com.slms.dto.*;

import java.math.BigDecimal;

public final class Mappers {

    private Mappers() {
    }

    public static AuthDtos.MemberSummary member(MemberProfile m) {
        if (m == null) {
            return null;
        }
        return new AuthDtos.MemberSummary(m.getId(), m.getRollNumber(), m.getDepartment(), m.getStudyYear(),
                m.getTier(), m.getMembershipExpiry(), m.isBlocked(), m.getLateReturns());
    }

    public static AuthDtos.UserSummary user(User u, MemberProfile m) {
        return new AuthDtos.UserSummary(u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                u.getStatus().name(), u.getCreatedAt().toLocalDate(), member(m));
    }

    public static BookDtos.BookResponse book(Book b, long totalCopies, long availableCopies) {
        return new BookDtos.BookResponse(b.getId(), b.getIsbn13(), b.getTitle(), b.getSubtitle(), b.getAuthors(),
                b.getPublisher(), b.getPublishYear(), b.getLanguage(), b.getPages(),
                b.getCategory() != null ? b.getCategory().getId() : null,
                b.getCategory() != null ? b.getCategory().getName() : null,
                b.getDescription(), b.getCoverUrl(), b.getTags(), round(b.getAvgRating()), b.getRatingCount(),
                totalCopies, availableCopies);
    }

    public static BookDtos.CopyResponse copy(BookCopy c) {
        return new BookDtos.CopyResponse(c.getId(), c.getAccessionNo(), c.getBook().getId(),
                c.getBook().getTitle(), c.getShelf(), c.getCondition(), c.getStatus());
    }

    public static LoanDtos.LoanResponse loan(Loan l, long overdueDays, BigDecimal accruingFine, boolean renewable) {
        MemberProfile m = l.getMember();
        return new LoanDtos.LoanResponse(l.getId(), l.getCopy().getId(), l.getCopy().getAccessionNo(),
                l.getBook().getId(), l.getBook().getTitle(), l.getBook().getAuthors(),
                m != null ? m.getId() : null,
                m != null && m.getUser() != null ? m.getUser().getName() : null,
                m != null ? m.getRollNumber() : null,
                l.getIssuedBy() != null ? l.getIssuedBy().getName() : "System",
                l.getIssuedAt(), l.getDueAt(), l.getReturnedAt(), l.getRenewCount(), l.getStatus().name(),
                l.getRiskScore() != null ? round(l.getRiskScore()) : null,
                l.getRiskBand() != null ? l.getRiskBand().name() : null,
                overdueDays, accruingFine, renewable);
    }

    public static FineDtos.FineResponse fine(Fine f) {
        return new FineDtos.FineResponse(f.getId(), f.getLoan().getId(),
                f.getLoan().getBook() != null ? f.getLoan().getBook().getTitle() : null,
                f.getMember().getId(),
                f.getMember().getUser() != null ? f.getMember().getUser().getName() : null,
                f.getMember().getRollNumber(), f.getAmount(), f.getReason(), f.getStatus().name(),
                f.getCreatedAt(), f.getSettledAt(), f.getWaiverNote());
    }

    public static ReservationDtos.ReservationResponse reservation(Reservation r, long availableCopies) {
        return new ReservationDtos.ReservationResponse(r.getId(), r.getBook().getId(), r.getBook().getTitle(),
                r.getMember().getId(),
                r.getMember().getUser() != null ? r.getMember().getUser().getName() : null,
                r.getRequestedAt(), r.getQueuePosition(), r.getReadyAt(), r.getHoldExpiresAt(),
                r.getStatus().name(), availableCopies);
    }

    public static BookDtos.ReviewResponse review(Review r) {
        return new BookDtos.ReviewResponse(r.getId(), r.getBook().getId(),
                r.getMember().getUser() != null ? r.getMember().getUser().getName() : "Member",
                r.getRating(), r.getComment(), r.getCreatedAt());
    }

    public static NotificationDtos.NotificationResponse notification(Notification n) {
        return new NotificationDtos.NotificationResponse(n.getId(), n.getType().name(), n.getMessage(),
                n.getCreatedAt(), n.getReadAt());
    }

    public static BookDtos.CategoryResponse category(Category c, long bookCount) {
        return new BookDtos.CategoryResponse(c.getId(), c.getName(), bookCount);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
