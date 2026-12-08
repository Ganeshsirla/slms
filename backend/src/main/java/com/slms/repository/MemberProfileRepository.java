package com.slms.repository;

import com.slms.domain.entity.MemberProfile;
import com.slms.domain.enums.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface MemberProfileRepository extends JpaRepository<MemberProfile, Long>,
        JpaSpecificationExecutor<MemberProfile> {

    Optional<MemberProfile> findByUser_Id(Long userId);

    Optional<MemberProfile> findByRollNumberIgnoreCase(String rollNumber);

    boolean existsByRollNumberIgnoreCase(String rollNumber);

    long countByBlockedFalse();

    long countByUser_Status(UserStatus status);
}
