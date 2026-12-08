package com.slms.repository;

import com.slms.domain.entity.Loan;
import com.slms.domain.enums.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long>, JpaSpecificationExecutor<Loan> {

    List<Loan> findByMember_IdAndStatusInOrderByIssuedAtDesc(Long memberId, Collection<LoanStatus> statuses);

    long countByMember_IdAndStatusIn(Long memberId, Collection<LoanStatus> statuses);

    List<Loan> findByStatusIn(Collection<LoanStatus> statuses);

    List<Loan> findByStatusAndDueAtBetween(LoanStatus status, LocalDateTime from, LocalDateTime to);

    List<Loan> findByStatusAndDueAtBefore(LoanStatus status, LocalDateTime moment);

    List<Loan> findByStatusAndIssuedAtBetween(LoanStatus status, LocalDateTime from, LocalDateTime to);

    long countByStatusIn(Collection<LoanStatus> statuses);

    long countByStatusAndIssuedAtBetween(LoanStatus status, LocalDateTime from, LocalDateTime to);

    long countByBook_IdAndStatusIn(Long bookId, Collection<LoanStatus> statuses);

    boolean existsByMember_IdAndBook_IdAndStatusIn(Long memberId, Long bookId, Collection<LoanStatus> statuses);

    boolean existsByBook_IdAndStatusIn(Long bookId, Collection<LoanStatus> statuses);

    List<Loan> findByMember_IdOrderByIssuedAtDesc(Long memberId);

    List<Loan> findByIssuedAtGreaterThanEqual(LocalDateTime from);

    long countByIssuedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByStatusInAndDueAtBefore(Collection<LoanStatus> statuses, LocalDateTime moment);
}
