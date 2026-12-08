package com.slms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class FineDtos {

    private FineDtos() {
    }

    public record FineResponse(Long id, Long loanId, String bookTitle, Long memberId, String memberName,
                               String rollNumber, BigDecimal amount, String reason, String status,
                               LocalDateTime createdAt, LocalDateTime settledAt, String waiverNote) {
    }

    public record SettleRequest(@Size(max = 40) String method) {
    }

    public record WaiveRequest(@NotBlank(message = "A reason is required to waive a fine") @Size(max = 500) String note) {
    }

    public record FineSummary(BigDecimal unpaidTotal, long unpaidCount, BigDecimal blockedThreshold, boolean borrowingBlocked) {
    }
}
