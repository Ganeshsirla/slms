package com.slms.service;

import com.slms.domain.entity.*;
import com.slms.domain.enums.*;
import com.slms.dto.LoanDtos;
import com.slms.exception.ApiException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private BookCopyRepository copyRepository;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private MemberProfileRepository memberRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private SettingsService settingsService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AuditService auditService;
    @Mock
    private RiskService riskService;
    @Mock
    private ReservationService reservationService;
    @Mock
    private FineService fineService;
    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private LoanService loanService;

    private User librarian() {
        User user = new User("Meera Nair", "librarian@slms.local", "hash", Role.LIBRARIAN, UserStatus.ACTIVE);
        user.setId(1L);
        return user;
    }

    private MemberProfile member() {
        User user = new User("Aarav Mehta", "aarav@student.slms.local", "hash", Role.STUDENT, UserStatus.ACTIVE);
        user.setId(4L);
        MemberProfile member = new MemberProfile();
        member.setId(2L);
        member.setUser(user);
        member.setRollNumber("2023CSE001");
        member.setDepartment("Computer Science");
        member.setTier(MembershipTier.UG);
        member.setMembershipExpiry(LocalDate.now().plusYears(1));
        return member;
    }

    private BookCopy availableCopy() {
        Category category = new Category("Computer Science");
        Book book = new Book();
        book.setId(7L);
        book.setTitle("Operating Systems: Three Easy Pieces");
        book.setAuthors("Arpaci-Dusseau");
        book.setCategory(category);
        BookCopy copy = new BookCopy();
        copy.setId(5L);
        copy.setAccessionNo("SLMS-1001");
        copy.setBook(book);
        copy.setStatus(BookStatus.AVAILABLE);
        return copy;
    }

    @Test
    void issuesCopyAndComputesDueDateFromTierSettings() {
        MemberProfile member = member();
        BookCopy copy = availableCopy();
        when(currentUserService.requireUser()).thenReturn(librarian());
        when(currentUserService.isStaff()).thenReturn(true);
        when(memberRepository.findById(2L)).thenReturn(Optional.of(member));
        when(copyRepository.findById(5L)).thenReturn(Optional.of(copy));
        when(settingsService.getInt("loan.limit.UG", 3)).thenReturn(3);
        when(loanRepository.countByMember_IdAndStatusIn(eq(2L), anyList())).thenReturn(0L);
        when(fineService.unpaidTotal(2L)).thenReturn(BigDecimal.ZERO);
        when(settingsService.getDecimal(eq("fine.blockThreshold"), any())).thenReturn(new BigDecimal("100.00"));
        when(settingsService.getInt("loan.days.UG", 14)).thenReturn(14);
        when(reservationService.holdForOtherMember(7L, 2L)).thenReturn(null);
        when(riskService.assess(any(Loan.class)))
                .thenReturn(new RiskService.RiskAssessment(0.18, RiskBand.LOW));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            loan.setId(77L);
            return loan;
        });

        LoanDtos.LoanResponse response = loanService.issue(new LoanDtos.IssueRequest(2L, 5L, null));

        assertThat(response.id()).isEqualTo(77L);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.riskBand()).isEqualTo("LOW");
        assertThat(copy.getStatus()).isEqualTo(BookStatus.ON_LOAN);
        assertThat(response.dueAt()).isAfter(LocalDateTime.now().plusDays(13));
        verify(reservationService).fulfillHold(7L, 2L);
        verify(notificationService).notify(eq(member.getUser()), eq(NotificationType.LOAN_ISSUED), anyString());
        verify(auditService).record(eq("LOAN_ISSUED"), eq("Loan"), eq(77L), isNull(), anyMap());
    }

    @Test
    void rejectsBorrowingWhenLoanLimitReached() {
        when(currentUserService.requireUser()).thenReturn(librarian());
        when(currentUserService.isStaff()).thenReturn(true);
        when(memberRepository.findById(2L)).thenReturn(Optional.of(member()));
        when(copyRepository.findById(5L)).thenReturn(Optional.of(availableCopy()));
        when(settingsService.getInt("loan.limit.UG", 3)).thenReturn(3);
        when(loanRepository.countByMember_IdAndStatusIn(eq(2L), anyList())).thenReturn(3L);

        assertThatThrownBy(() -> loanService.issue(new LoanDtos.IssueRequest(2L, 5L, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Loan limit reached");
        verify(loanRepository, never()).save(any());
    }

    @Test
    void rejectsBorrowingWhenUnpaidFinesExceedTheLimit() {
        when(currentUserService.requireUser()).thenReturn(librarian());
        when(currentUserService.isStaff()).thenReturn(true);
        when(memberRepository.findById(2L)).thenReturn(Optional.of(member()));
        when(copyRepository.findById(5L)).thenReturn(Optional.of(availableCopy()));
        when(settingsService.getInt("loan.limit.UG", 3)).thenReturn(3);
        when(loanRepository.countByMember_IdAndStatusIn(eq(2L), anyList())).thenReturn(0L);
        when(fineService.unpaidTotal(2L)).thenReturn(new BigDecimal("150.00"));
        when(settingsService.getDecimal(eq("fine.blockThreshold"), any())).thenReturn(new BigDecimal("100.00"));

        assertThatThrownBy(() -> loanService.issue(new LoanDtos.IssueRequest(2L, 5L, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Unpaid fines");
        verify(loanRepository, never()).save(any());
    }

    @Test
    void rejectsUnavailableCopy() {
        BookCopy copy = availableCopy();
        copy.setStatus(BookStatus.ON_LOAN);
        when(currentUserService.requireUser()).thenReturn(librarian());
        when(currentUserService.isStaff()).thenReturn(true);
        when(memberRepository.findById(2L)).thenReturn(Optional.of(member()));
        when(copyRepository.findById(5L)).thenReturn(Optional.of(copy));
        when(settingsService.getInt("loan.limit.UG", 3)).thenReturn(3);
        when(loanRepository.countByMember_IdAndStatusIn(eq(2L), anyList())).thenReturn(0L);
        when(fineService.unpaidTotal(2L)).thenReturn(BigDecimal.ZERO);
        when(settingsService.getDecimal(eq("fine.blockThreshold"), any())).thenReturn(new BigDecimal("100.00"));
        when(reservationService.holdForOtherMember(7L, 2L)).thenReturn(null);

        assertThatThrownBy(() -> loanService.issue(new LoanDtos.IssueRequest(2L, 5L, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void rejectsExpiredMembership() {
        MemberProfile expired = member();
        expired.setMembershipExpiry(LocalDate.now().minusDays(1));
        when(currentUserService.requireUser()).thenReturn(librarian());
        when(currentUserService.isStaff()).thenReturn(true);
        when(memberRepository.findById(2L)).thenReturn(Optional.of(expired));
        when(copyRepository.findById(5L)).thenReturn(Optional.of(availableCopy()));

        assertThatThrownBy(() -> loanService.issue(new LoanDtos.IssueRequest(2L, 5L, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Membership expired");
    }

    @Test
    void renewExtendsDueDateAndCountsAttempt() {
        BookCopy copy = availableCopy();
        copy.setStatus(BookStatus.ON_LOAN);
        Loan loan = new Loan();
        loan.setId(9L);
        loan.setCopy(copy);
        loan.setBook(copy.getBook());
        loan.setMember(member());
        loan.setIssuedAt(LocalDateTime.now().minusDays(3));
        loan.setDueAt(LocalDateTime.now().plusDays(11));
        loan.setStatus(LoanStatus.ACTIVE);
        LocalDateTime originalDue = loan.getDueAt();

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(currentUserService.requireMember()).thenReturn(loan.getMember());
        when(currentUserService.isStaff()).thenReturn(false);
        when(settingsService.getInt("loan.maxRenewals", 2)).thenReturn(2);
        when(reservationRepository.existsByBook_IdAndStatusIn(eq(7L), anyList())).thenReturn(false);
        when(settingsService.getInt("loan.days.UG", 14)).thenReturn(14);
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanDtos.LoanResponse response = loanService.renew(9L);

        assertThat(loan.getRenewCount()).isEqualTo(1);
        assertThat(loan.getDueAt()).isEqualTo(originalDue.plusDays(14));
        assertThat(response.renewCount()).isEqualTo(1);
    }

    @Test
    void renewalIsBlockedWhenSomeoneIsWaiting() {
        BookCopy copy = availableCopy();
        copy.setStatus(BookStatus.ON_LOAN);
        Loan loan = new Loan();
        loan.setId(9L);
        loan.setCopy(copy);
        loan.setBook(copy.getBook());
        loan.setMember(member());
        loan.setIssuedAt(LocalDateTime.now().minusDays(3));
        loan.setDueAt(LocalDateTime.now().plusDays(11));
        loan.setStatus(LoanStatus.ACTIVE);

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(currentUserService.requireMember()).thenReturn(loan.getMember());
        when(currentUserService.isStaff()).thenReturn(false);
        when(settingsService.getInt("loan.maxRenewals", 2)).thenReturn(2);
        when(reservationRepository.existsByBook_IdAndStatusIn(eq(7L), anyList())).thenReturn(true);

        assertThatThrownBy(() -> loanService.renew(9L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("waiting");
    }

    @Test
    void renewalStopsAfterTwoAttempts() {
        BookCopy copy = availableCopy();
        copy.setStatus(BookStatus.ON_LOAN);
        Loan loan = new Loan();
        loan.setId(9L);
        loan.setCopy(copy);
        loan.setBook(copy.getBook());
        loan.setMember(member());
        loan.setIssuedAt(LocalDateTime.now().minusDays(3));
        loan.setDueAt(LocalDateTime.now().plusDays(11));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewCount(2);

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(currentUserService.requireMember()).thenReturn(loan.getMember());
        when(currentUserService.isStaff()).thenReturn(false);
        when(settingsService.getInt("loan.maxRenewals", 2)).thenReturn(2);

        assertThatThrownBy(() -> loanService.renew(9L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Renewal limit reached");
    }

    @Test
    void overdueDaysAreCountedFromTheDueDate() {
        Loan loan = new Loan();
        loan.setDueAt(LocalDateTime.now().minusDays(4));
        loan.setStatus(LoanStatus.ACTIVE);

        assertThat(loanService.overdueDays(loan)).isEqualTo(4);
    }
}
