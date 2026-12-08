package com.slms.domain.entity;

import com.slms.domain.enums.MembershipTier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "member_profiles")
@Getter
@Setter
@NoArgsConstructor
public class MemberProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "roll_number", nullable = false, unique = true, length = 40)
    private String rollNumber;

    @Column(nullable = false, length = 80)
    private String department;

    @Column(name = "study_year")
    private Integer studyYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipTier tier = MembershipTier.UG;

    @Column(name = "membership_expiry", nullable = false)
    private LocalDate membershipExpiry;

    @Column(nullable = false)
    private boolean blocked = false;

    /** Count of late returns; a feature of the risk model. */
    @Column(name = "late_returns", nullable = false)
    private int lateReturns = 0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public boolean isMembershipValidOn(LocalDate date) {
        return membershipExpiry != null && !membershipExpiry.isBefore(date);
    }
}
