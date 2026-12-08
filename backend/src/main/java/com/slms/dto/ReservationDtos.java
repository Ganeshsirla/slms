package com.slms.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public final class ReservationDtos {

    private ReservationDtos() {
    }

    public record CreateRequest(@NotNull(message = "Choose a book") Long bookId) {
    }

    public record ReservationResponse(Long id, Long bookId, String bookTitle, Long memberId, String memberName,
                                      LocalDateTime requestedAt, int queuePosition, LocalDateTime readyAt,
                                      LocalDateTime holdExpiresAt, String status, long availableCopies) {
    }
}
