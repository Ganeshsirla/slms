package com.slms.repository;

import com.slms.domain.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUser_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<Notification> findTop20ByUser_IdOrderByCreatedAtDesc(Long userId);

    List<Notification> findByUser_IdAndReadAtIsNull(Long userId);

    long countByUser_IdAndReadAtIsNull(Long userId);
}
