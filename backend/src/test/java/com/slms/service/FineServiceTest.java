package com.slms.service;

import com.slms.domain.entity.*;
import com.slms.domain.enums.FineStatus;
import com.slms.domain.enums.MembershipTier;
import com.slms.repository.FineRepository;
import com.slms.security.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FineServiceTest {

    @Mock
    private FineRepository fineRepository;
    @Mock
    private SettingsService settingsService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AuditService auditService;
    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private FineService fineService;

    private Loan loan() {
        User user = new User("Aarav", "aarav@student.slms.local", "hash",
                com.slms.domain.enums.Role.STUDENT, com.slms.domain.enums.UserStatus.ACTIVE);
        user.setId(4L);
        MemberProfile member = new MemberProfile();
        member.setId(2L);
        member.setUser(user);
        member.setRollNumber("2023CSE001");
        member.setTier(MembershipTier.UG);
        member.setMembershipExpiry(LocalDate.now().plusYears(1));

        Book book = new Book();
        book.setTitle("Operating Systems");
        book.setAuthors("Arpaci-Dusseau");
        Loan loan = new Loan();
        loan.setId(9L);
        loan.setMember(member);
        loan.setBook(book);
        loan.setIssuedAt(LocalDateTime.now().minusDays(20));
        loan.setDueAt(LocalDateTime.now().minusDays(5));
        return loan;
    }

    @Test
    void chargesPerDayBeyondGrace() {
        Loan loan = loan();
        when(settingsService.getInt("fine.graceDays", 2)).thenReturn(2);
        when(fineRepository.existsByLoan_Id(9L)).thenReturn(false);
        when(settingsService.getDecimal(eq("fine.perDay"), any())).thenReturn(new BigDecimal("5.00"));
        when(fineRepository.save(any(Fine.class))).thenAnswer(invocation -> {
            Fine fine = invocation.getArgument(0);
            fine.setId(30L);
            return fine;
        });

        Fine fine = fineService.assessOverdueFine(loan, 5);

        assertThat(fine).isNotNull();
        // 5 days late - 2 grace days = 3 chargeable days * 5.00
        assertThat(fine.getAmount()).isEqualByComparingTo("15.00");
        assertThat(fine.getStatus()).isEqualTo(FineStatus.UNPAID);
        verify(notificationService).notify(eq(loan.getMember().getUser()), any(), anyString());
        verify(auditService).record(eq("FINE_ADDED"), eq("Fine"), eq(30L), isNull(), anyMap());
    }

    @Test
    void noFineWithinGracePeriod() {
        when(settingsService.getInt("fine.graceDays", 2)).thenReturn(2);

        assertThat(fineService.assessOverdueFine(loan(), 2)).isNull();
        verify(fineRepository, never()).save(any());
    }

    @Test
    void oneFinePerLoanCannotBeChargedTwice() {
        Loan loan = loan();
        when(settingsService.getInt("fine.graceDays", 2)).thenReturn(2);
        when(fineRepository.existsByLoan_Id(9L)).thenReturn(true);

        assertThat(fineService.assessOverdueFine(loan, 9)).isNull();
        verify(fineRepository, never()).save(any());
    }

    @Test
    void settlingAnUnpaidFineRecordsTheActor() {
        Loan loan = loan();
        Fine fine = new Fine();
        fine.setId(30L);
        fine.setLoan(loan);
        fine.setMember(loan.getMember());
        fine.setAmount(new BigDecimal("15.00"));
        fine.setReason("Overdue");
        fine.setStatus(FineStatus.UNPAID);
        when(fineRepository.findById(30L)).thenReturn(Optional.of(fine));
        when(currentUserService.requireUser()).thenReturn(new User("Lib", "lib@slms.local", "hash",
                com.slms.domain.enums.Role.LIBRARIAN, com.slms.domain.enums.UserStatus.ACTIVE));
        when(fineRepository.save(any(Fine.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = fineService.settle(30L, "UPI");

        assertThat(response.status()).isEqualTo("PAID");
        assertThat(fine.getWaiverNote()).isEqualTo("UPI");
        assertThat(fine.getSettledAt()).isNotNull();
    }
}
