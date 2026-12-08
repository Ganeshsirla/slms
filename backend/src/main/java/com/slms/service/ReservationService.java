package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.Reservation;
import com.slms.domain.enums.BookStatus;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.ReservationStatus;
import com.slms.dto.ReservationDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.BookRepository;
import com.slms.repository.ReservationRepository;
import com.slms.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reservation rules:
 * <ul>
 *   <li>One open reservation per member per title.</li>
 *   <li>Queue is FIFO by requestedAt; queuePosition is recomputed after removals.</li>
 *   <li>When a copy comes back the first person in the queue gets a hold window
 *       (reservation.holdHours, default 24h) and the copy is marked RESERVED.</li>
 *   <li>An expired hold passes the copy to the next person in the queue.</li>
 * </ul>
 */
@Service
public class ReservationService {

    private static final List<ReservationStatus> OPEN = List.of(ReservationStatus.PENDING,
            ReservationStatus.READY);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final CurrentUserService currentUserService;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public ReservationService(ReservationRepository reservationRepository, BookRepository bookRepository,
                              BookCopyRepository copyRepository, CurrentUserService currentUserService,
                              SettingsService settingsService, NotificationService notificationService,
                              AuditService auditService) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.currentUserService = currentUserService;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional
    public ReservationDtos.ReservationResponse create(Long bookId) {
        MemberProfile member = currentUserService.requireMember();
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Book not found"));

        long available = copyRepository.countByBook_IdAndStatus(bookId, BookStatus.AVAILABLE);
        if (available > 0) {
            throw ApiException.badRequest("A copy is available right now - borrow it instead of reserving.");
        }
        if (reservationRepository.existsByBook_IdAndMember_IdAndStatusIn(bookId, member.getId(), OPEN)) {
            throw ApiException.conflict("You are already in the queue for this title.");
        }
        if (!member.isMembershipValidOn(java.time.LocalDate.now())) {
            throw ApiException.forbidden("Your membership has expired; please renew at the library desk.");
        }

        int position = (int) reservationRepository.countByBook_IdAndStatusIn(bookId, OPEN) + 1;
        Reservation reservation = new Reservation();
        reservation.setBook(book);
        reservation.setMember(member);
        reservation.setRequestedAt(LocalDateTime.now());
        reservation.setQueuePosition(position);
        reservation.setStatus(ReservationStatus.PENDING);
        Reservation saved = reservationRepository.save(reservation);

        auditService.record("RESERVATION_CREATED", "Reservation", saved.getId(), null,
                Map.of("bookId", bookId, "position", position));
        return Mappers.reservation(saved, available);
    }

    @Transactional
    public void cancel(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
        MemberProfile member = currentUserService.requireMember();
        boolean staff = currentUserService.isStaff();
        if (!staff && !reservation.getMember().getId().equals(member.getId())) {
            throw ApiException.forbidden("That reservation belongs to another member");
        }
        if (!reservation.isOpen()) {
            throw ApiException.conflict("This reservation is already " + reservation.getStatus().name().toLowerCase());
        }
        boolean wasReady = reservation.getStatus() == ReservationStatus.READY;
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);
        resequence(reservation.getBook().getId());
        if (wasReady) {
            releaseReservedCopy(reservation.getBook().getId());
            offerNextAvailable(reservation.getBook());
        }
        auditService.record("RESERVATION_CANCELLED", "Reservation", reservationId, null, null);
    }

    @Transactional(readOnly = true)
    public List<ReservationDtos.ReservationResponse> mine() {
        MemberProfile member = currentUserService.requireMember();
        return reservationRepository.findByMember_IdAndStatusInOrderByRequestedAtDesc(member.getId(), OPEN)
                .stream()
                .map(r -> Mappers.reservation(r,
                        copyRepository.countByBook_IdAndStatus(r.getBook().getId(), BookStatus.AVAILABLE)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationDtos.ReservationResponse> queueFor(Long bookId) {
        return reservationRepository.findByBook_IdAndStatusInOrderByQueuePositionAsc(bookId, OPEN).stream()
                .map(r -> Mappers.reservation(r,
                        copyRepository.countByBook_IdAndStatus(bookId, BookStatus.AVAILABLE)))
                .toList();
    }

    /**
     * Called on return: hand the returned copy to the first person waiting.
     * Returns the reservation that got the hold, or null if nobody was waiting.
     */
    @Transactional
    public Reservation offerNextAvailable(Book book) {
        Optional<Reservation> existingHold = reservationRepository
                .findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(book.getId(), ReservationStatus.READY);
        if (existingHold.isPresent()) {
            return existingHold.get();
        }
        Optional<Reservation> next = reservationRepository
                .findFirstByBook_IdAndStatusOrderByRequestedAtAsc(book.getId(), ReservationStatus.PENDING);
        if (next.isEmpty()) {
            return null;
        }
        Reservation reservation = next.get();
        int holdHours = settingsService.getInt("reservation.holdHours", 24);
        LocalDateTime now = LocalDateTime.now();
        reservation.setStatus(ReservationStatus.READY);
        reservation.setReadyAt(now);
        reservation.setHoldExpiresAt(now.plusHours(holdHours));
        reservationRepository.save(reservation);

        // Hold a physical copy for the member.
        copyRepository.findByBook_IdAndStatus(book.getId(), BookStatus.AVAILABLE).stream().findFirst()
                .ifPresent(copy -> {
                    copy.setStatus(BookStatus.RESERVED);
                    copyRepository.save(copy);
                });

        notificationService.notify(reservation.getMember().getUser(), NotificationType.RESERVATION_AVAILABLE,
                "\"" + book.getTitle() + "\" is ready for you. Collect it within " + holdHours
                        + " hours or it passes to the next member.");
        auditService.record("RESERVATION_READY", "Reservation", reservation.getId(), null,
                Map.of("bookId", book.getId(), "holdHours", holdHours));
        return reservation;
    }

    /** Scheduled job: expire stale holds and pass the copy on. */
    @Transactional
    public int expireStaleHolds() {
        List<Reservation> stale = reservationRepository.findByStatusAndHoldExpiresAtBefore(
                ReservationStatus.READY, LocalDateTime.now());
        for (Reservation reservation : stale) {
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);
            notificationService.notify(reservation.getMember().getUser(), NotificationType.RESERVATION_EXPIRED,
                    "Your hold on \"" + reservation.getBook().getTitle()
                            + "\" expired. You can join the queue again or ask a librarian.");
            releaseReservedCopy(reservation.getBook().getId());
            resequence(reservation.getBook().getId());
            offerNextAvailable(reservation.getBook());
            auditService.record("RESERVATION_EXPIRED", "Reservation", reservation.getId(), null, null);
        }
        return stale.size();
    }

    /** True when this book is held for somebody else (blocks a walk-in borrow). */
    @Transactional(readOnly = true)
    public Reservation holdForOtherMember(Long bookId, Long memberId) {
        return reservationRepository.findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(bookId,
                        ReservationStatus.READY)
                .filter(r -> !r.getMember().getId().equals(memberId))
                .orElse(null);
    }

    @Transactional
    public void fulfillHold(Long bookId, Long memberId) {
        reservationRepository.findFirstByBook_IdAndStatusOrderByRequestedAtAsc(bookId, ReservationStatus.READY)
                .filter(r -> r.getMember().getId().equals(memberId))
                .ifPresent(r -> {
                    r.setStatus(ReservationStatus.FULFILLED);
                    reservationRepository.save(r);
                    resequence(bookId);
                });
    }

    private void releaseReservedCopy(Long bookId) {
        if (reservationRepository.findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(bookId,
                ReservationStatus.READY).isEmpty()) {
            copyRepository.findByBook_IdAndStatus(bookId, BookStatus.RESERVED).stream().findFirst()
                    .ifPresent(copy -> {
                        copy.setStatus(BookStatus.AVAILABLE);
                        copyRepository.save(copy);
                    });
        }
    }

    private void resequence(Long bookId) {
        List<Reservation> pending = reservationRepository.findByBook_IdAndStatusOrderByRequestedAtAsc(
                bookId, ReservationStatus.PENDING);
        int position = 1;
        for (Reservation r : pending) {
            if (r.getQueuePosition() != position) {
                r.setQueuePosition(position);
                reservationRepository.save(r);
            }
            position++;
        }
    }
}
