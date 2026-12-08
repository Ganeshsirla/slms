package com.slms.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record DashboardStats(long loansIssuedToday, long overdueLoans, long activeMembers,
                                 BigDecimal finesCollectedThisMonth, long totalBooks, long totalCopies,
                                 long availableCopies, long pendingApprovals, long pendingReservations,
                                 long highRiskLoans) {
    }

    public record SeriesPoint(String label, long value) {
    }

    public record TopBook(Long bookId, String title, String authors, long loans) {
    }

    public record CategorySlice(String category, long copies, long loans) {
    }

    public record CategoryForecast(String category, List<SeriesPoint> monthlyLoans, double movingAverage3,
                                   double slope, double growthPercent, String action, String explanation) {
    }

    public record AcquisitionResponse(List<CategoryForecast> categories, List<String> buyMore,
                                      List<String> weeding, String method) {
    }

    public record DashboardResponse(DashboardStats stats, List<SeriesPoint> monthlyLoans,
                                    List<TopBook> topBooks, List<CategorySlice> categoryDistribution,
                                    LoanDtos.LoanResponse highRiskLoan, List<LoanDtos.LoanResponse> atRisk,
                                    AcquisitionResponse acquisitions) {
    }

    public record MemberAdminResponse(Long memberId, Long userId, String name, String email, String rollNumber,
                                      String department, Integer studyYear, String tier, LocalDate membershipExpiry,
                                      boolean blocked, int lateReturns, String accountStatus, LocalDateTime joinedAt,
                                      long activeLoans) {
    }

    public record MemberUpdateRequest(@NotNull com.slms.domain.enums.MembershipTier tier,
                                      LocalDate membershipExpiry, Boolean blocked) {
    }

    public record ApproveRequest(@Min(1) Integer loanLimit, LocalDate membershipExpiry, Boolean blocked) {
    }

    public record RoleUpdateRequest(@NotBlank String role) {
    }

    public record SettingResponse(String key, String value, String description) {
    }

    public record SettingUpdateRequest(@NotBlank String value) {
    }

    public record AuditEntry(Long id, Long actorId, String actorName, String action, String entity,
                             String entityId, String beforeJson, String afterJson, LocalDateTime at) {
    }

    public record UserAdminResponse(Long id, String name, String email, String role, String status,
                                    LocalDateTime createdAt) {
    }

    public record NudgeRequest(@NotBlank String message) {
    }
}
