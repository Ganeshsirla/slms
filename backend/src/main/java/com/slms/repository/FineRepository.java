package com.slms.repository;

import com.slms.domain.entity.Fine;
import com.slms.domain.enums.FineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface FineRepository extends JpaRepository<Fine, Long> {

    List<Fine> findByMember_IdOrderByCreatedAtDesc(Long memberId);

    List<Fine> findByMember_IdAndStatus(Long memberId, FineStatus status);

    Page<Fine> findByStatus(FineStatus status, Pageable pageable);

    List<Fine> findByStatus(FineStatus status);

    long countByMember_IdAndStatus(Long memberId, FineStatus status);

    boolean existsByLoan_Id(Long loanId);

    @Query("select coalesce(sum(f.amount), 0) from Fine f where f.member.id = :memberId and f.status = :status")
    BigDecimal sumAmountByMemberAndStatus(@Param("memberId") Long memberId, @Param("status") FineStatus status);

    @Query("select coalesce(sum(f.amount), 0) from Fine f where f.status = :status and f.settledAt >= :from")
    BigDecimal sumCollectedSince(@Param("status") FineStatus status, @Param("from") LocalDateTime from);
}
