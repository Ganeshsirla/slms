package com.slms.repository;

import com.slms.domain.entity.Reservation;
import com.slms.domain.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByBook_IdAndStatusOrderByRequestedAtAsc(Long bookId, ReservationStatus status);

    List<Reservation> findByBook_IdAndStatusInOrderByQueuePositionAsc(Long bookId, Collection<ReservationStatus> statuses);

    List<Reservation> findByMember_IdAndStatusInOrderByRequestedAtDesc(Long memberId, Collection<ReservationStatus> statuses);

    List<Reservation> findByStatusIn(Collection<ReservationStatus> statuses);

    List<Reservation> findByStatusAndHoldExpiresAtBefore(ReservationStatus status, LocalDateTime moment);

    Optional<Reservation> findFirstByBook_IdAndStatusOrderByRequestedAtAsc(Long bookId, ReservationStatus status);

    Optional<Reservation> findFirstByBook_IdAndStatusOrderByHoldExpiresAtAsc(Long bookId, ReservationStatus status);

    long countByBook_IdAndStatus(Long bookId, ReservationStatus status);

    long countByStatus(ReservationStatus status);

    List<Reservation> findByStatusOrderByRequestedAtAsc(ReservationStatus status);

    long countByBook_IdAndStatusIn(Long bookId, Collection<ReservationStatus> statuses);

    boolean existsByBook_IdAndMember_IdAndStatusIn(Long bookId, Long memberId, Collection<ReservationStatus> statuses);

    boolean existsByBook_IdAndStatusIn(Long bookId, Collection<ReservationStatus> statuses);
}
