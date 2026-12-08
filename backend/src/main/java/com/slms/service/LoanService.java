package com.slms.service;

import com.slms.domain.entity.*;
import com.slms.domain.enums.*;
import com.slms.dto.CommonDtos;
import com.slms.dto.FineDtos;
import com.slms.dto.LoanDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.*;
import com.slms.security.CurrentUserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class LoanService {

    private static final List<LoanStatus> OPEN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    private final LoanRepository loanRepository;
    private final BookCopyRepository copyRepository;
    private final BookRepository bookRepository;
    private final MemberProfileRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final RiskService riskService;
    private final ReservationService reservationService;
    private final FineService fineService;
    private final CurrentUserService currentUserService;

    public LoanService(LoanRepository loanRepository, BookCopyRepository copyRepository,
                       BookRepository bookRepository, MemberProfileRepository memberRepository,
                       ReservationRepository reservationRepository, SettingsService settingsService,
                       NotificationService notificationService, AuditService auditService,
                       RiskService riskService, ReservationService reservationService,
                       FineService fineService, CurrentUserService currentUserService) {
        this.loanRepository = loanRepository;
        this.copyRepository = copyRepository;
        this.bookRepository = bookRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.riskService = riskService;
        this.reservationService = reservationService;
        this.fineService = fineService;
        this.currentUserService = currentUserService;
    }

    /**
     * Issue a copy. Every guard below is a real library rule and is validated
     * server-side: active membership, not blocked, loan limit, unpaid-fine cap,
     * copy availability, and respect for another member's hold.
     */
    @Transactional
    public LoanDtos.LoanResponse issue(LoanDtos.IssueRequest request) {
        User actor = currentUserService.requireUser();
        MemberProfile member = memberRepository.findById(request.memberId())
                .orElseThrow(() -> ApiException.notFound("Member not found"));
        BookCopy copy = resolveCopy(request);
        LocalDateTime now = LocalDateTime.now();

        if (!currentUserService.isStaff()
                && (member.getUser() == null || !member.getUser().getId().equals(actor.getId()))) {
            throw ApiException.forbidden("Students can only borrow for themselves");
        }
        if (!member.isMembershipValidOn(now.toLocalDate())) {
            throw ApiException.forbidden("Membership expired on " + member.getMembershipExpiry()
                    + ". Please renew at the library desk.");
        }
        if (member.isBlocked()) {
            throw ApiException.forbidden("This membership is blocked. Please contact the library desk.");
        }
        if (member.getUser() != null && member.getUser().getStatus() != UserStatus.ACTIVE) {
            throw ApiException.forbidden("This membership is not active yet.");
        }

        int limit = settingsService.getInt(member.getTier().limitSettingKey(),
                member.getTier().defaultLoanLimit());
        long activeLoans = loanRepository.countByMember_IdAndStatusIn(member.getId(), OPEN_STATUSES);
        if (activeLoans >= limit) {
            throw ApiException.badRequest("Loan limit reached (" + limit + " for " + member.getTier()
                    + "). Return a book before borrowing another.");
        }

        BigDecimal unpaid = fineService.unpaidTotal(member.getId());
        BigDecimal threshold = settingsService.getDecimal("fine.blockThreshold", new BigDecimal("100.00"));
        if (unpaid.compareTo(threshold) > 0) {
            throw ApiException.forbidden("Unpaid fines of " + unpaid + " exceed the "
                    + threshold + " limit. Settle them at the library desk before borrowing.");
        }

        Reservation hold = reservationService.holdForOtherMember(copy.getBook().getId(), member.getId());
        if (hold != null) {
            throw ApiException.conflict("This title is on hold for another member until "
                    + hold.getHoldExpiresAt() + ".");
        }
        if (!copy.isAvailable()) {
            throw ApiException.conflict("Copy " + copy.getAccessionNo() + " is not available ("
                    + copy.getStatus().name() + ").");
        }

        int loanDays = settingsService.getInt(member.getTier().daysSettingKey(),
                member.getTier().defaultLoanDays());
        copy.setStatus(BookStatus.ON_LOAN);
        copyRepository.save(copy);

        Loan loan = new Loan();
        loan.setCopy(copy);
        loan.setBook(copy.getBook());
        loan.setMember(member);
        loan.setIssuedBy(actor);
        loan.setIssuedAt(now);
        loan.setDueAt(now.plusDays(loanDays));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewCount(0);
        RiskService.RiskAssessment risk = riskService.assess(loan);
        loan.setRiskScore(risk.probability());
        loan.setRiskBand(risk.band());
        Loan saved = loanRepository.save(loan);

        reservationService.fulfillHold(copy.getBook().getId(), member.getId());

        notificationService.notify(member.getUser(), NotificationType.LOAN_ISSUED,
                "\"" + copy.getBook().getTitle() + "\" is due on " + saved.getDueAt().toLocalDate() + ".");
        auditService.record("LOAN_ISSUED", "Loan", saved.getId(), null,
                Map.of("copy", copy.getAccessionNo(), "member", member.getRollNumber(),
                        "dueAt", saved.getDueAt().toString()));
        return toResponse(saved);
    }

    @Transactional
    public LoanDtos.ReturnResponse returnLoan(Long loanId, LoanDtos.ReturnRequest request) {
        Loan loan = requireLoan(loanId);
        if (!loan.isActive()) {
            throw ApiException.conflict("This loan is already closed");
        }
        LocalDateTime now = LocalDateTime.now();
        long overdueDays = Math.max(0,
                ChronoUnit.DAYS.between(loan.getDueAt().toLocalDate(), now.toLocalDate()));

        loan.setReturnedAt(now);
        loan.setStatus(LoanStatus.RETURNED);
        loanRepository.save(loan);

        BookCopy copy = loan.getCopy();
        if (request != null && request.condition() != null && !request.condition().isBlank()) {
            String reported = request.condition().trim().toUpperCase();
            copy.setCondition(reported);
            if ("DAMAGED".equals(reported) || "LOST".equals(reported)) {
                copy.setStatus(BookStatus.valueOf(reported));
            }
        }
        if (copy.getStatus() == BookStatus.ON_LOAN) {
            copy.setStatus(BookStatus.AVAILABLE);
        }

        if (overdueDays > 0) {
            loan.getMember().setLateReturns(loan.getMember().getLateReturns() + 1);
            memberRepository.save(loan.getMember());
        }
        Fine fine = fineService.assessOverdueFine(loan, overdueDays);

        // Offer the returned copy to the next member in the reservation queue.
        Reservation offered = null;
        if (copy.getStatus() == BookStatus.AVAILABLE) {
            copyRepository.save(copy);
            offered = reservationService.offerNextAvailable(loan.getBook());
        } else {
            copyRepository.save(copy);
        }

        auditService.record("LOAN_RETURNED", "Loan", loan.getId(),
                Map.of("status", "ACTIVE"),
                Map.of("status", "RETURNED", "overdueDays", overdueDays));

        String message;
        if (overdueDays == 0) {
            message = "Returned on time.";
        } else if (fine != null) {
            message = "Returned " + overdueDays + " day(s) late; a fine of " + fine.getAmount() + " was added.";
        } else {
            message = "Returned " + overdueDays + " day(s) late, within the grace period.";
        }
        if (offered != null) {
            message += " The copy is now held for the next member in the queue.";
        }
        return new LoanDtos.ReturnResponse(toResponse(loan), fine == null ? null : Mappers.fine(fine),
                offered == null ? null : offered.getId(), message);
    }

    @Transactional
    public LoanDtos.LoanResponse renew(Long loanId) {
        Loan loan = requireLoan(loanId);
        MemberProfile member = currentUserService.requireMember();
        if (!currentUserService.isStaff() && !loan.getMember().getId().equals(member.getId())) {
            throw ApiException.forbidden("You can only renew your own loans");
        }
        if (!loan.isActive()) {
            throw ApiException.conflict("This loan is already closed");
        }
        int maxRenewals = settingsService.getInt("loan.maxRenewals", 2);
        if (loan.getRenewCount() >= maxRenewals) {
            throw ApiException.badRequest("Renewal limit reached (" + maxRenewals + "). Please return the book.");
        }
        if (loan.isOverdue(LocalDateTime.now())) {
            throw ApiException.badRequest("Overdue loans cannot be renewed. Please return the book.");
        }
        if (reservationRepository.existsByBook_IdAndStatusIn(loan.getBook().getId(),
                List.of(ReservationStatus.PENDING, ReservationStatus.READY))) {
            throw ApiException.conflict("Another member is waiting for this title, so it cannot be renewed.");
        }
        int loanDays = settingsService.getInt(loan.getMember().getTier().daysSettingKey(),
                loan.getMember().getTier().defaultLoanDays());
        loan.setDueAt(loan.getDueAt().plusDays(loanDays));
        loan.setRenewCount(loan.getRenewCount() + 1);
        Loan saved = loanRepository.save(loan);

        notificationService.notify(loan.getMember().getUser(), NotificationType.LOAN_ISSUED,
                "\"" + loan.getBook().getTitle() + "\" was renewed. New due date: "
                        + saved.getDueAt().toLocalDate() + ".");
        auditService.record("LOAN_RENEWED", "Loan", loanId, null,
                Map.of("renewCount", saved.getRenewCount(), "dueAt", saved.getDueAt().toString()));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<LoanDtos.LoanResponse> list(String status, Long memberId, Long bookId,
                                                               Boolean overdueOnly, String riskBand,
                                                               int page, int size) {
        Specification<Loan> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                predicates.add(cb.equal(root.get("status"), LoanStatus.valueOf(status.toUpperCase())));
            }
            if (memberId != null) {
                predicates.add(cb.equal(root.get("member").get("id"), memberId));
            }
            if (bookId != null) {
                predicates.add(cb.equal(root.get("book").get("id"), bookId));
            }
            if (Boolean.TRUE.equals(overdueOnly)) {
                predicates.add(root.get("status").in(OPEN_STATUSES));
                predicates.add(cb.lessThan(root.get("dueAt"), LocalDateTime.now()));
            }
            if (riskBand != null && !riskBand.isBlank()) {
                predicates.add(cb.equal(root.get("riskBand"), RiskBand.valueOf(riskBand.toUpperCase())));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        var result = loanRepository.findAll(spec, PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "issuedAt")));
        return CommonDtos.PageResponse.of(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<LoanDtos.LoanResponse> mine() {
        MemberProfile member = currentUserService.requireMember();
        return loanRepository.findByMember_IdOrderByIssuedAtDesc(member.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LoanDtos.LoanResponse> myActive() {
        MemberProfile member = currentUserService.requireMember();
        return loanRepository.findByMember_IdAndStatusInOrderByIssuedAtDesc(member.getId(), OPEN_STATUSES)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LoanDtos.LoanResponse> overdue() {
        return loanRepository.findByStatusIn(OPEN_STATUSES).stream()
                .filter(l -> l.isOverdue(LocalDateTime.now()))
                .sorted(Comparator.comparing(Loan::getDueAt))
                .map(this::toResponse)
                .toList();
    }

    /** Worst-first risk list for the librarian console. */
    @Transactional
    public List<LoanDtos.LoanResponse> atRisk(int limit) {
        List<Loan> open = loanRepository.findByStatusIn(OPEN_STATUSES);
        List<LoanDtos.LoanResponse> scored = new ArrayList<>();
        for (Loan loan : open) {
            RiskService.RiskAssessment assessment = riskService.assess(loan);
            loan.setRiskScore(assessment.probability());
            loan.setRiskBand(assessment.band());
            loanRepository.save(loan);
            scored.add(toResponse(loan));
        }
        scored.sort(Comparator.comparing((LoanDtos.LoanResponse r) ->
                        r.riskScore() == null ? 0.0 : r.riskScore()).reversed());
        return limit > 0 && scored.size() > limit ? scored.subList(0, limit) : scored;
    }

    /** Scheduled: flip ACTIVE loans past due to OVERDUE and notify the member once. */
    @Transactional
    public int refreshOverdueFlags() {
        List<Loan> overdue = loanRepository.findByStatusAndDueAtBefore(LoanStatus.ACTIVE, LocalDateTime.now());
        for (Loan loan : overdue) {
            loan.setStatus(LoanStatus.OVERDUE);
            loanRepository.save(loan);
            notificationService.notify(loan.getMember().getUser(), NotificationType.OVERDUE,
                    "\"" + loan.getBook().getTitle() + "\" was due on " + loan.getDueAt().toLocalDate()
                            + ". Please return it; fines accrue daily.");
        }
        return overdue.size();
    }

    /** Scheduled: friendly reminder two days before the due date. */
    @Transactional
    public int sendDueSoonReminders() {
        LocalDateTime now = LocalDateTime.now();
        List<Loan> dueSoon = loanRepository.findByStatusAndDueAtBetween(LoanStatus.ACTIVE, now,
                now.plusDays(2));
        for (Loan loan : dueSoon) {
            notificationService.notify(loan.getMember().getUser(), NotificationType.DUE_SOON,
                    "\"" + loan.getBook().getTitle() + "\" is due on " + loan.getDueAt().toLocalDate() + ".");
        }
        return dueSoon.size();
    }

    public LoanDtos.LoanResponse toResponse(Loan loan) {
        return Mappers.loan(loan, overdueDays(loan), accruingFine(loan), isRenewable(loan));
    }

    public long overdueDays(Loan loan) {
        LocalDate end = loan.getReturnedAt() != null ? loan.getReturnedAt().toLocalDate() : LocalDate.now();
        long days = ChronoUnit.DAYS.between(loan.getDueAt().toLocalDate(), end);
        return Math.max(0, days);
    }

    public BigDecimal accruingFine(Loan loan) {
        if (!loan.isActive()) {
            return BigDecimal.ZERO;
        }
        int grace = settingsService.getInt("fine.graceDays", 2);
        long chargeable = overdueDays(loan) - grace;
        if (chargeable <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal rate = settingsService.getDecimal("fine.perDay", new BigDecimal("5.00"));
        return rate.multiply(BigDecimal.valueOf(chargeable));
    }

    public boolean isRenewable(Loan loan) {
        if (!loan.isActive() || loan.isOverdue(LocalDateTime.now())) {
            return false;
        }
        int maxRenewals = settingsService.getInt("loan.maxRenewals", 2);
        if (loan.getRenewCount() >= maxRenewals) {
            return false;
        }
        return !reservationRepository.existsByBook_IdAndStatusIn(loan.getBook().getId(),
                List.of(ReservationStatus.PENDING, ReservationStatus.READY));
    }

    private Loan requireLoan(Long loanId) {
        return loanRepository.findById(loanId).orElseThrow(() -> ApiException.notFound("Loan not found"));
    }

    private BookCopy resolveCopy(LoanDtos.IssueRequest request) {
        if (request.copyId() != null) {
            return copyRepository.findById(request.copyId())
                    .orElseThrow(() -> ApiException.notFound("Copy not found"));
        }
        if (request.accessionNo() != null && !request.accessionNo().isBlank()) {
            return copyRepository.findByAccessionNoIgnoreCase(request.accessionNo().trim())
                    .orElseThrow(() -> ApiException.notFound("No copy with accession number "
                            + request.accessionNo()));
        }
        throw ApiException.badRequest("Provide a copyId or an accession number");
    }

    @Transactional(readOnly = true)
    public Collection<LoanStatus> openStatuses() {
        return OPEN_STATUSES;
    }

    @Transactional(readOnly = true)
    public long countOpenForBook(Long bookId) {
        return loanRepository.countByBook_IdAndStatusIn(bookId, OPEN_STATUSES);
    }

    @Transactional(readOnly = true)
    public Book requireBook(Long bookId) {
        return bookRepository.findById(bookId).orElseThrow(() -> ApiException.notFound("Book not found"));
    }

    @Transactional(readOnly = true)
    public FineDtos.FineSummary fineSummaryFor(Long memberId) {
        return fineService.summaryFor(memberId);
    }
}
