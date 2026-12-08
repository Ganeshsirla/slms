package com.slms.service;

import com.slms.domain.entity.Loan;
import com.slms.domain.enums.LoanStatus;
import com.slms.domain.enums.MembershipTier;
import com.slms.domain.enums.RiskBand;
import com.slms.repository.FineRepository;
import com.slms.repository.LoanRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.chrono.ChronoLocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Overdue risk model.
 *
 * <p>A logistic regression with fixed, hand-chosen coefficients - no training
 * pipeline, no black box:
 *
 * <pre>
 * z = -2.20 + 0.050*daysBorrowed + 0.600*pastLateReturns + 0.250*activeLoans
 *          + tierWeight - 0.400*? + 0.800*hasUnpaidFines
 * p = 1 / (1 + e^-z)
 * </pre>
 *
 * <p>Tier weight is +0.30 for UG, +0.05 for PG and -0.40 for FACULTY (longer
 * loan periods and more borrowing experience reduce risk). Bands come from
 * system_settings (risk.mediumThreshold / risk.highThreshold) so librarians can
 * tune sensitivity without code changes.
 *
 * <p>The coefficients are a documented prior, not a scientifically fitted
 * model. docs/report-notes.md states this plainly and explains how they could be
 * refitted against realised overdue data.
 */
@Service
public class RiskService {

    public static final double INTERCEPT = -2.20;
    public static final double DAYS_COEFFICIENT = 0.050;
    public static final double LATE_COEFFICIENT = 0.600;
    public static final double ACTIVE_LOANS_COEFFICIENT = 0.250;
    public static final double FINES_COEFFICIENT = 0.800;
    private static final int MAX_DAYS_CONSIDERED = 60;

    private final FineRepository fineRepository;
    private final LoanRepository loanRepository;
    private final SettingsService settingsService;

    public RiskService(FineRepository fineRepository, LoanRepository loanRepository,
                       SettingsService settingsService) {
        this.fineRepository = fineRepository;
        this.loanRepository = loanRepository;
        this.settingsService = settingsService;
    }

    public record RiskFeatures(int daysBorrowed, int pastLateReturns, int activeLoans,
                               MembershipTier tier, boolean hasUnpaidFines) {
    }

    public record RiskAssessment(double probability, RiskBand band) {
    }

    /** Pure scoring function - unit tested with fixed inputs. */
    public double probability(RiskFeatures features) {
        int days = Math.max(0, Math.min(features.daysBorrowed(), MAX_DAYS_CONSIDERED));
        double z = INTERCEPT
                + DAYS_COEFFICIENT * days
                + LATE_COEFFICIENT * Math.max(0, features.pastLateReturns())
                + ACTIVE_LOANS_COEFFICIENT * Math.max(0, features.activeLoans())
                + tierWeight(features.tier())
                + (features.hasUnpaidFines() ? FINES_COEFFICIENT : 0.0);
        return 1.0 / (1.0 + Math.exp(-z));
    }

    /** Pure banding function - thresholds injected so it stays testable. */
    public RiskAssessment band(double probability, double mediumThreshold, double highThreshold) {
        RiskBand band = probability >= highThreshold ? RiskBand.HIGH
                : probability >= mediumThreshold ? RiskBand.MEDIUM : RiskBand.LOW;
        return new RiskAssessment(round(probability), band);
    }

    /** Scores an existing loan using data already in the database. */
    public RiskAssessment assess(Loan loan) {
        int daysBorrowed = (int) ChronoUnit.DAYS.between(
                loan.getIssuedAt().toLocalDate(), LocalDate.now());
        int activeLoans = (int) loanRepository.countByMember_IdAndStatusIn(loan.getMember().getId(),
                List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE));
        BigDecimal unpaid = fineRepository.sumAmountByMemberAndStatus(loan.getMember().getId(),
                com.slms.domain.enums.FineStatus.UNPAID);
        RiskFeatures features = new RiskFeatures(daysBorrowed, loan.getMember().getLateReturns(),
                activeLoans, loan.getMember().getTier(), unpaid != null && unpaid.signum() > 0);
        double p = probability(features);
        return band(p,
                settingsService.getDecimal("risk.mediumThreshold", new BigDecimal("0.33")).doubleValue(),
                settingsService.getDecimal("risk.highThreshold", new BigDecimal("0.66")).doubleValue());
    }

    private double tierWeight(MembershipTier tier) {
        if (tier == null) {
            return 0.0;
        }
        return switch (tier) {
            case UG -> 0.30;
            case PG -> 0.05;
            case FACULTY -> -0.40;
        };
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    /** Exposed for the demo UI: how many days until due (negative = overdue). */
    public long daysUntilDue(Loan loan) {
        return ChronoUnit.DAYS.between(LocalDate.now(), ChronoLocalDateTime.from(loan.getDueAt()).toLocalDate());
    }
}
