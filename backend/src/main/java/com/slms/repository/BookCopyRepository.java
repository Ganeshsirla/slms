package com.slms.repository;

import com.slms.domain.entity.BookCopy;
import com.slms.domain.enums.BookStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    Optional<BookCopy> findByAccessionNoIgnoreCase(String accessionNo);

    boolean existsByAccessionNoIgnoreCase(String accessionNo);

    List<BookCopy> findByBook_IdOrderByAccessionNoAsc(Long bookId);

    List<BookCopy> findByBook_IdIn(Collection<Long> bookIds);

    List<BookCopy> findByBook_IdAndStatus(Long bookId, BookStatus status);

    List<BookCopy> findByStatus(BookStatus status);

    long countByBook_Id(Long bookId);

    long countByBook_IdAndStatus(Long bookId, BookStatus status);

    long countByBook_IdAndStatusIn(Long bookId, Collection<BookStatus> statuses);

    long countByStatus(BookStatus status);

    List<BookCopy> findAll();
}
