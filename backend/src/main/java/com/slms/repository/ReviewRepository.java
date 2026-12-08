package com.slms.repository;

import com.slms.domain.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByBook_IdOrderByCreatedAtDesc(Long bookId);

    Optional<Review> findByBook_IdAndMember_Id(Long bookId, Long memberId);

    long countByBook_Id(Long bookId);

    @Query("select coalesce(avg(r.rating), 0) from Review r where r.book.id = :bookId")
    double averageRating(@Param("bookId") Long bookId);
}
