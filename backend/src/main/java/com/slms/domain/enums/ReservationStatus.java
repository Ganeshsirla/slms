package com.slms.domain.enums;

public enum ReservationStatus {
    /** In the FIFO queue, waiting for a copy. */
    PENDING,
    /** A copy is held for this member until holdExpiresAt. */
    READY,
    FULFILLED,
    CANCELLED,
    EXPIRED
}
