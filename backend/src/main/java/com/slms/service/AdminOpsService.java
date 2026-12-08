package com.slms.service;

import com.slms.domain.entity.AuditLog;
import com.slms.domain.entity.Loan;
import com.slms.domain.entity.User;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.Role;
import com.slms.dto.AdminDtos;
import com.slms.dto.CommonDtos;
import com.slms.exception.ApiException;
import com.slms.repository.AuditLogRepository;
import com.slms.repository.LoanRepository;
import com.slms.repository.UserRepository;
import com.slms.security.CurrentUserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AdminOpsService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final LoanRepository loanRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrentUserService currentUserService;

    public AdminOpsService(UserRepository userRepository, AuditLogRepository auditLogRepository,
                           LoanRepository loanRepository, NotificationService notificationService,
                           AuditService auditService, CurrentUserService currentUserService) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.loanRepository = loanRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<AdminDtos.UserAdminResponse> users(String query, int page, int size) {
        var spec = (org.springframework.data.jpa.domain.Specification<User>) (root, critQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                String like = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<User> result = userRepository.findAll(spec, PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), 100), Sort.by("id")));
        return CommonDtos.PageResponse.of(result, this::toUserResponse);
    }

    @Transactional
    public AdminDtos.UserAdminResponse updateRole(Long userId, String role) {
        User actor = currentUserService.requireUser();
        if (actor.getId().equals(userId)) {
            throw ApiException.badRequest("You cannot change your own role");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        Role target;
        try {
            target = Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Role must be STUDENT, LIBRARIAN or ADMIN");
        }
        Role previous = user.getRole();
        user.setRole(target);
        User saved = userRepository.save(user);
        auditService.record("ROLE_CHANGED", "User", userId, Map.of("role", previous.name()),
                Map.of("role", target.name()));
        return toUserResponse(saved);
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<AdminDtos.AuditEntry> audit(String entity, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
        Page<AuditLog> result = (entity == null || entity.isBlank())
                ? auditLogRepository.findAllByOrderByAtDesc(pageable)
                : auditLogRepository.findByEntityOrderByAtDesc(entity, pageable);
        Set<Long> actorIds = result.getContent().stream().map(AuditLog::getActorId)
                .filter(id -> id != null).collect(java.util.stream.Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        userRepository.findAllById(actorIds).forEach(u -> names.put(u.getId(), u.getName()));
        return CommonPaged(result, names);
    }

    private CommonDtos.PageResponse<AdminDtos.AuditEntry> CommonPaged(Page<AuditLog> result,
                                                                      Map<Long, String> names) {
        List<AdminDtos.AuditEntry> entries = result.getContent().stream()
                .map(log -> new AdminDtos.AuditEntry(log.getId(), log.getActorId(),
                        log.getActorId() == null ? "System" : names.getOrDefault(log.getActorId(), "Unknown"),
                        log.getAction(), log.getEntity(), log.getEntityId(),
                        log.getBeforeJson(), log.getAfterJson(), log.getAt()))
                .toList();
        return new CommonDtos.PageResponse<>(entries, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
    }

    @Transactional
    public CommonDtos.MessageResponse nudge(Long loanId, String message) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> ApiException.notFound("Loan not found"));
        notificationService.notify(loan.getMember().getUser(), NotificationType.NUDGE, message);
        auditService.record("NUDGE_SENT", "Loan", loanId, null, Map.of("message", message));
        return new CommonDtos.MessageResponse("Reminder sent to " + loan.getMember().getUser().getName());
    }

    private AdminDtos.UserAdminResponse toUserResponse(User user) {
        return new AdminDtos.UserAdminResponse(user.getId(), user.getName(), user.getEmail(),
                user.getRole().name(), user.getStatus().name(), user.getCreatedAt());
    }
}
