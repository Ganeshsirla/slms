package com.slms.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class LoanDtos {

    private LoanDtos() {
    }

    /** Either copyId or accessionNo identifies the physical copy (QR scan sends accessionNo). */
    public record IssueRequest(
            @NotNull(message = "Choose a member") Long memberId,
            Long copyId,
            String accessionNo
    ) {
    }

    /**
     * Physical condition reported at the desk: GOOD, FAIR, POOR, DAMAGED or LOST.
     * DAMAGED/LOST remove the copy from circulation; anything else shelves it.
     */
    public record ReturnRequest(String condition) {
    }

    public record LoanResponse(
            Long id, Long copyId, String accessionNo, Long bookId, String bookTitle, String bookAuthors,
            Long memberId, String memberName, String rollNumber, String issuedByName,
            LocalDateTime issuedAt, LocalDateTime dueAt, LocalDateTime returnedAt,
            int renewCount, String status, Double riskScore, String riskBand,
            long overdueDays, BigDecimal accruingFine, boolean renewable
    ) {
    }

    public record ReturnResponse(LoanResponse loan, FineDtos.FineResponse fine,
                                 Long offeredToReservationId, String message) {
    }
}
