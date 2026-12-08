package com.slms.service;

import com.slms.domain.entity.*;
import com.slms.domain.enums.*;
import com.slms.dto.LoanDtos;
import com.slms.repository.*;
import com.slms.security.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReturnLoanTest {

    @Mock private LoanRepository loanRepository;
    @Mock private BookCopyRepository copyRepository;
    @Mock private BookRepository bookRepository;
    @Mock private MemberProfileRepository memberRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private SettingsService settingsService;
    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;
    @Mock private RiskService riskService;
    @Mock private ReservationService reservationService;
    @Mock private FineService fineService;
    @Mock private CurrentUserService currentUserService;

    @InjectMocks private LoanService loanService;

    private Loan overdueLoan() {
        User user = new User("Aarav", "aarav@student.slms.local", "hash", Role.STUDENT, UserStatus.ACTIVE);
        MemberProfile member = new MemberProfile();
        member.setId(2L);
        member.setUser(user);
        member.setRollNumber("2023CSE001");
        member.setTier(MembershipTier.UG);
        member.setMembershipExpiry(LocalDate.now().plusYears(1));

        Book book = new Book();
        book.setId(7L);
        book.setTitle("Learning SQL");
        book.setAuthors("Alan Beaulieu");
        BookCopy copy = new BookCopy();
        copy.setId(5L);
        copy.setAccessionNo("SLMS-1001");
        copy.setBook(book);
        copy.setStatus(BookStatus.ON_LOAN);

        Loan loan = new Loan();
        loan.setId(9L);
        loan.setCopy(copy);
        loan.setBook(book);
        loan.setMember(member);
        loan.setIssuedAt(LocalDateTime.now().minusDays(25));
        loan.setDueAt(LocalDateTime.now().minusDays(5));
        loan.setStatus(LoanStatus.ACTIVE);
        return loan;
    }

    @Test
    void returnShelvesCopyAndOffersItToTheQueue() {
        Loan loan = overdueLoan();
        Reservation ready = new Reservation();
        ready.setId(12L);

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(memberRepository.save(any(MemberProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(fineService.assessOverdueFine(any(Loan.class), eq(5L))).thenReturn(null);
        when(copyRepository.save(any(BookCopy.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reservationService.offerNextAvailable(any(Book.class))).thenReturn(ready);

        LoanDtos.ReturnResponse response = loanService.returnLoan(9L,
                new LoanDtos.ReturnRequest("FAIR"));

        assertThat(response.loan().status()).isEqualTo("RETURNED");
        assertThat(loan.getCopy().getStatus()).isEqualTo(BookStatus.AVAILABLE);
        assertThat(loan.getCopy().getCondition()).isEqualTo("FAIR");
        assertThat(loan.getMember().getLateReturns()).isEqualTo(1);
        assertThat(response.offeredToReservationId()).isEqualTo(12L);
        assertThat(response.message()).contains("held for the next member");
        verify(auditService).record(eq("LOAN_RETURNED"), eq("Loan"), eq(9L), anyMap(), anyMap());
    }

    @Test
    void damagedReturnDoesNotGoBackOnTheShelf() {
        Loan loan = overdueLoan();
        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(memberRepository.save(any(MemberProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(fineService.assessOverdueFine(any(Loan.class), anyLong())).thenReturn(null);
        when(copyRepository.save(any(BookCopy.class))).thenAnswer(inv -> inv.getArgument(0));

        loanService.returnLoan(9L, new LoanDtos.ReturnRequest("DAMAGED"));

        assertThat(loan.getCopy().getStatus()).isEqualTo(BookStatus.DAMAGED);
        verify(reservationService, never()).offerNextAvailable(any());
    }

    @Test
    void lateReturnIsChargedThroughFineService() {
        Loan loan = overdueLoan();
        Fine fine = new Fine();
        fine.setId(33L);
        fine.setLoan(loan);
        fine.setMember(loan.getMember());
        fine.setAmount(new BigDecimal("15.00"));
        fine.setReason("Overdue by 5 day(s)");
        fine.setStatus(FineStatus.UNPAID);

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(memberRepository.save(any(MemberProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(fineService.assessOverdueFine(any(Loan.class), eq(5L))).thenReturn(fine);
        when(copyRepository.save(any(BookCopy.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanDtos.ReturnResponse response = loanService.returnLoan(9L, new LoanDtos.ReturnRequest("GOOD"));

        assertThat(response.fine()).isNotNull();
        assertThat(response.fine().amount()).isEqualByComparingTo("15.00");
        assertThat(response.message()).contains("fine of 15.00");
        assertThat(response.loan().overdueDays()).isEqualTo(5);
    }
}
