package com.slms.domain.entity;

import com.slms.domain.enums.ReservationStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "reservations")
@Getter
@Setter
@NoArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private MemberProfile member;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column(name = "queue_position", nullable = false)
    private int queuePosition;

    @Column(name = "ready_at")
    private LocalDateTime readyAt;

    @Column(name = "hold_expires_at")
    private LocalDateTime holdExpiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.PENDING;

    /** True while the member is still waiting (queue or hold window). */
    public boolean isOpen() {
        return status == ReservationStatus.PENDING || status == ReservationStatus.READY;
    }

    public boolean isHoldExpired(LocalDateTime now) {
        return status == ReservationStatus.READY && holdExpiresAt != null && holdExpiresAt.isBefore(now);
    }
}
