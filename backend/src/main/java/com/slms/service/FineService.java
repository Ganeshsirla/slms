package com.slms.service;

import com.slms.domain.entity.Fine;
import com.slms.domain.entity.Loan;
import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.User;
import com.slms.domain.enums.FineStatus;
import com.slms.domain.enums.NotificationType;
import com.slms.dto.CommonDtos;
import com.slms.dto.FineDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.FineRepository;
import com.slms.security.CurrentUserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class FineService {

    private final FineRepository fineRepository;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrentUserService currentUserService;

    public FineService(FineRepository fineRepository, SettingsService settingsService,
                       NotificationService notificationService, AuditService auditService,
                       CurrentUserService currentUserService) {
        this.fineRepository = fineRepository;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currentUserService = currentUserService;
    }

    /**
     * Called when a loan is returned. Grace days are free; each further day costs
     * fine.perDay. One fine per loan, so a repeated call cannot double-charge.
     */
    @Transactional
    public Fine assessOverdueFine(Loan loan, long overdueDays) {
        int grace = settingsService.getInt("fine.graceDays", 2);
        long chargeableDays = overdueDays - grace;
        if (chargeableDays <= 0 || fineRepository.existsByLoan_Id(loan.getId())) {
            return null;
        }
        BigDecimal rate = settingsService.getDecimal("fine.perDay", new BigDecimal("5.00"));
        BigDecimal amount = rate.multiply(BigDecimal.valueOf(chargeableDays));
        Fine fine = new Fine();
        fine.setLoan(loan);
        fine.setMember(loan.getMember());
        fine.setAmount(amount);
        fine.setReason("Overdue by " + overdueDays + " day(s), " + grace + " grace day(s) applied");
        fine.setStatus(FineStatus.UNPAID);
        fine.setCreatedAt(LocalDateTime.now());
        Fine saved = fineRepository.save(fine);

        notificationService.notify(loan.getMember().getUser(), NotificationType.FINE_ADDED,
                "A fine of " + amount + " was added for the late return of \""
                        + loan.getBook().getTitle() + "\".");
        auditService.record("FINE_ADDED", "Fine", saved.getId(), null,
                Map.of("amount", amount.toPlainString(), "loanId", loan.getId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<FineDtos.FineResponse> mine() {
        MemberProfile member = currentUserService.requireMember();
        return fineRepository.findByMember_IdOrderByCreatedAtDesc(member.getId()).stream()
                .map(Mappers::fine)
                .toList();
    }

    @Transactional(readOnly = true)
    public FineDtos.FineSummary mySummary() {
        MemberProfile member = currentUserService.requireMember();
        return summaryFor(member.getId());
    }

    @Transactional(readOnly = true)
    public FineDtos.FineSummary summaryFor(Long memberId) {
        BigDecimal unpaid = fineRepository.sumAmountByMemberAndStatus(memberId, FineStatus.UNPAID);
        long count = fineRepository.countByMember_IdAndStatus(memberId, FineStatus.UNPAID);
        BigDecimal threshold = settingsService.getDecimal("fine.blockThreshold", new BigDecimal("100.00"));
        return new FineDtos.FineSummary(unpaid, count, threshold, unpaid.compareTo(threshold) > 0);
    }

    public BigDecimal unpaidTotal(Long memberId) {
        BigDecimal unpaid = fineRepository.sumAmountByMemberAndStatus(memberId, FineStatus.UNPAID);
        return unpaid == null ? BigDecimal.ZERO : unpaid;
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<FineDtos.FineResponse> list(String status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status))
                ? fineRepository.findAll(pageable)
                : fineRepository.findByStatus(FineStatus.valueOf(status.toUpperCase()), pageable);
        return CommonDtos.PageResponse.of(result, Mappers::fine);
    }

    @Transactional
    public FineDtos.FineResponse settle(Long fineId, String method) {
        Fine fine = require(fineId);
        if (fine.getStatus() != FineStatus.UNPAID) {
            throw ApiException.conflict("This fine is already " + fine.getStatus().name().toLowerCase());
        }
        User actor = currentUserService.requireUser();
        fine.setStatus(FineStatus.PAID);
        fine.setSettledAt(LocalDateTime.now());
        fine.setSettledBy(actor);
        fine.setWaiverNote(method == null || method.isBlank() ? "Cash" : method.trim());
        Fine saved = fineRepository.save(fine);
        notificationService.notify(fine.getMember().getUser(), NotificationType.FINE_SETTLED,
                "Your fine of " + fine.getAmount() + " has been settled. Thank you.");
        auditService.record("FINE_SETTLED", "Fine", fineId, Map.of("status", "UNPAID"), Map.of("status", "PAID"));
        return Mappers.fine(saved);
    }

    @Transactional
    public FineDtos.FineResponse waive(Long fineId, String note) {
        Fine fine = require(fineId);
        if (fine.getStatus() != FineStatus.UNPAID) {
            throw ApiException.conflict("This fine is already " + fine.getStatus().name().toLowerCase());
        }
        User actor = currentUserService.requireUser();
        fine.setStatus(FineStatus.WAIVED);
        fine.setSettledAt(LocalDateTime.now());
        fine.setSettledBy(actor);
        fine.setWaiverNote(note.trim());
        Fine saved = fineRepository.save(fine);
        notificationService.notify(fine.getMember().getUser(), NotificationType.FINE_SETTLED,
                "The fine of " + fine.getAmount() + " on your account was waived. Reason: " + note.trim());
        auditService.record("FINE_WAIVED", "Fine", fineId, Map.of("status", "UNPAID"),
                Map.of("status", "WAIVED", "note", note.trim()));
        return Mappers.fine(saved);
    }

    private Fine require(Long fineId) {
        return fineRepository.findById(fineId).orElseThrow(() -> ApiException.notFound("Fine not found"));
    }
}
