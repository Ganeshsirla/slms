package com.slms.service;

import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.User;
import com.slms.domain.enums.LoanStatus;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.UserStatus;
import com.slms.dto.AdminDtos;
import com.slms.dto.CommonDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.LoanRepository;
import com.slms.repository.MemberProfileRepository;
import com.slms.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class MemberService {

    private static final List<LoanStatus> OPEN_LOANS = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    private final MemberProfileRepository memberRepository;
    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public MemberService(MemberProfileRepository memberRepository, UserRepository userRepository,
                         LoanRepository loanRepository, NotificationService notificationService,
                         AuditService auditService) {
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<AdminDtos.MemberAdminResponse> list(String query, String status, String tier,
                                                                      int page, int size) {
        Specification<MemberProfile> spec = (root, critQuery, cb) -> {
            Join<MemberProfile, User> user = root.join("user");
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                String like = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("name")), like),
                        cb.like(cb.lower(user.get("email")), like),
                        cb.like(cb.lower(root.get("rollNumber")), like)));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(user.get("status"), UserStatus.valueOf(status.toUpperCase())));
            }
            if (tier != null && !tier.isBlank()) {
                predicates.add(cb.equal(root.get("tier"),
                        com.slms.domain.enums.MembershipTier.valueOf(tier.toUpperCase())));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<MemberProfile> result = memberRepository.findAll(spec,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id")));
        return CommonDtos.PageResponse.of(result, this::toAdminResponse);
    }

    @Transactional(readOnly = true)
    public AdminDtos.MemberAdminResponse get(Long memberId) {
        MemberProfile member = requireMember(memberId);
        return toAdminResponse(member);
    }

    @Transactional
    public AdminDtos.MemberAdminResponse approve(Long memberId, AdminDtos.ApproveRequest request) {
        MemberProfile member = requireMember(memberId);
        User user = member.getUser();
        if (user.getStatus() == UserStatus.ACTIVE) {
            throw ApiException.conflict(user.getName() + " is already approved");
        }
        LocalDate expiry = request.membershipExpiry() != null ? request.membershipExpiry()
                : LocalDate.now().plusYears(1);
        if (!expiry.isAfter(LocalDate.now())) {
            throw ApiException.badRequest("Membership expiry must be in the future");
        }
        member.setMembershipExpiry(expiry);
        if (request.blocked() != null) {
            member.setBlocked(request.blocked());
        }
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
        memberRepository.save(member);

        notificationService.notify(user, NotificationType.ACCOUNT_APPROVED,
                "Your library membership is active until " + expiry + ". You can now borrow books.");
        auditService.record("MEMBER_APPROVED", "MemberProfile", member.getId(),
                Map.of("status", "PENDING"), Map.of("status", "ACTIVE", "expires", expiry.toString()));
        return toAdminResponse(member);
    }

    @Transactional
    public AdminDtos.MemberAdminResponse update(Long memberId, AdminDtos.MemberUpdateRequest request) {
        MemberProfile member = requireMember(memberId);
        User user = member.getUser();
        boolean wasBlocked = member.isBlocked();
        if (request.tier() != null) {
            member.setTier(request.tier());
        }
        if (request.membershipExpiry() != null) {
            member.setMembershipExpiry(request.membershipExpiry());
        }
        if (request.blocked() != null) {
            member.setBlocked(request.blocked());
        }
        memberRepository.save(member);
        if (wasBlocked != member.isBlocked()) {
            auditService.record(member.isBlocked() ? "MEMBER_BLOCKED" : "MEMBER_UNBLOCKED",
                    "MemberProfile", member.getId(), Map.of("blocked", wasBlocked),
                    Map.of("blocked", member.isBlocked()));
        }
        return toAdminResponse(member);
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.MemberAdminResponse> pending() {
        return userRepository.findByRoleAndStatus(com.slms.domain.enums.Role.STUDENT, UserStatus.PENDING)
                .stream()
                .map(u -> memberRepository.findByUser_Id(u.getId()).orElse(null))
                .filter(m -> m != null)
                .map(this::toAdminResponse)
                .toList();
    }

    private MemberProfile requireMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> ApiException.notFound("Member not found"));
    }

    private AdminDtos.MemberAdminResponse toAdminResponse(MemberProfile m) {
        User user = m.getUser();
        long active = loanRepository.countByMember_IdAndStatusIn(m.getId(), OPEN_LOANS);
        return new AdminDtos.MemberAdminResponse(m.getId(), user.getId(), user.getName(), user.getEmail(),
                m.getRollNumber(), m.getDepartment(), m.getStudyYear(), m.getTier().name(),
                m.getMembershipExpiry(), m.isBlocked(), m.getLateReturns(), user.getStatus().name(),
                user.getCreatedAt(), active);
    }
}
