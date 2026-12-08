package com.slms.service;

import com.slms.domain.entity.*;
import com.slms.domain.enums.BookStatus;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.ReservationStatus;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.BookRepository;
import com.slms.repository.ReservationRepository;
import com.slms.security.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private BookCopyRepository copyRepository;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private SettingsService settingsService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private ReservationService reservationService;

    private Book book() {
        Book book = new Book();
        book.setId(3L);
        book.setTitle("Learning SQL");
        book.setAuthors("Alan Beaulieu");
        return book;
    }

    private Reservation pending() {
        User user = new User("Diya", "diya@student.slms.local", "hash",
                com.slms.domain.enums.Role.STUDENT, com.slms.domain.enums.UserStatus.ACTIVE);
        MemberProfile member = new MemberProfile();
        member.setId(6L);
        member.setUser(user);
        member.setRollNumber("2023CSE014");
        Reservation reservation = new Reservation();
        reservation.setId(11L);
        reservation.setBook(book());
        reservation.setMember(member);
        reservation.setQueuePosition(1);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setRequestedAt(LocalDateTime.now().minusDays(2));
        return reservation;
    }

    @Test
    void returningACopyGivesTheFirstInQueueATwentyFourHourHold() {
        Reservation reservation = pending();
        BookCopy copy = new BookCopy();
        copy.setId(8L);
        copy.setBook(reservation.getBook());
        copy.setAccessionNo("SLMS-1044");
        copy.setStatus(BookStatus.AVAILABLE);

        when(reservationRepository.findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(3L,
                ReservationStatus.READY)).thenReturn(Optional.empty());
        when(reservationRepository.findFirstByBook_IdAndStatusOrderByRequestedAtAsc(3L,
                ReservationStatus.PENDING)).thenReturn(Optional.of(reservation));
        when(settingsService.getInt("reservation.holdHours", 24)).thenReturn(24);
        when(copyRepository.findByBook_IdAndStatus(3L, BookStatus.AVAILABLE)).thenReturn(List.of(copy));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        Reservation offered = reservationService.offerNextAvailable(reservation.getBook());

        assertThat(offered).isSameAs(reservation);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reservation.getHoldExpiresAt()).isAfter(LocalDateTime.now().plusHours(23));
        assertThat(copy.getStatus()).isEqualTo(BookStatus.RESERVED);
        verify(notificationService).notify(eq(reservation.getMember().getUser()),
                eq(NotificationType.RESERVATION_AVAILABLE), anyString());
    }

    @Test
    void noQueueLeavesTheCopyAvailable() {
        when(reservationRepository.findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(3L,
                ReservationStatus.READY)).thenReturn(Optional.empty());
        when(reservationRepository.findFirstByBook_IdAndStatusOrderByRequestedAtAsc(3L,
                ReservationStatus.PENDING)).thenReturn(Optional.empty());

        assertThat(reservationService.offerNextAvailable(book())).isNull();
        verify(copyRepository, never()).save(any());
    }

    @Test
    void expiredHoldIsReleasedAndPassedToTheNextMember() {
        Reservation expired = pending();
        expired.setStatus(ReservationStatus.READY);
        expired.setHoldExpiresAt(LocalDateTime.now().minusHours(1));
        BookCopy copy = new BookCopy();
        copy.setId(8L);
        copy.setBook(expired.getBook());
        copy.setAccessionNo("SLMS-1044");
        copy.setStatus(BookStatus.RESERVED);

        when(reservationRepository.findByStatusAndHoldExpiresAtBefore(eq(ReservationStatus.READY), any()))
                .thenReturn(List.of(expired));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(3L,
                ReservationStatus.READY)).thenReturn(Optional.empty());
        when(copyRepository.findByBook_IdAndStatus(3L, BookStatus.RESERVED)).thenReturn(List.of(copy));
        when(reservationRepository.findByBook_IdAndStatusOrderByRequestedAtAsc(3L,
                ReservationStatus.PENDING)).thenReturn(List.of());
        when(reservationRepository.findFirstByBook_IdAndStatusOrderByRequestedAtAsc(3L,
                ReservationStatus.PENDING)).thenReturn(Optional.empty());

        int expiredCount = reservationService.expireStaleHolds();

        assertThat(expiredCount).isEqualTo(1);
        assertThat(expired.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(copy.getStatus()).isEqualTo(BookStatus.AVAILABLE);
        verify(notificationService).notify(eq(expired.getMember().getUser()),
                eq(NotificationType.RESERVATION_EXPIRED), anyString());
        verify(auditService).record(eq("RESERVATION_EXPIRED"), eq("Reservation"), eq(11L), isNull(), isNull());
    }
}
