package com.slms.service;

import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.User;
import com.slms.domain.enums.MembershipTier;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.Role;
import com.slms.domain.enums.UserStatus;
import com.slms.dto.AuthDtos;
import com.slms.dto.CommonDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.MemberProfileRepository;
import com.slms.repository.UserRepository;
import com.slms.security.CurrentUserService;
import com.slms.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final MemberProfileRepository memberProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrentUserService currentUserService;

    public AuthService(UserRepository userRepository, MemberProfileRepository memberProfileRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, LoginRateLimiter rateLimiter,
                       NotificationService notificationService, AuditService auditService,
                       CurrentUserService currentUserService) {
        this.userRepository = userRepository;
        this.memberProfileRepository = memberProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currentUserService = currentUserService;
    }

    /**
     * Students self-register into PENDING; a librarian must approve before the
     * account can sign in or borrow. This is the membership approval flow.
     */
    @Transactional
    public CommonDtos.MessageResponse register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("An account with that email already exists");
        }
        if (memberProfileRepository.existsByRollNumberIgnoreCase(request.rollNumber())) {
            throw ApiException.conflict("That roll number is already registered");
        }
        User user = new User(request.name().trim(), request.email().trim().toLowerCase(),
                passwordEncoder.encode(request.password()), Role.STUDENT, UserStatus.PENDING);
        User savedUser = userRepository.save(user);

        MemberProfile member = new MemberProfile();
        member.setUser(savedUser);
        member.setRollNumber(request.rollNumber().trim().toUpperCase());
        member.setDepartment(request.department().trim());
        member.setStudyYear(request.studyYear());
        member.setTier(request.tier() == null ? MembershipTier.UG : request.tier());
        member.setMembershipExpiry(LocalDate.now().plusYears(1));
        member.setCreatedAt(LocalDateTime.now());
        memberProfileRepository.save(member);

        notificationService.notifyStaff(NotificationType.ACCOUNT_APPROVED,
                "New membership request: " + savedUser.getName() + " (" + member.getRollNumber() + ")");
        auditService.record("MEMBER_REGISTERED", "MemberProfile", member.getId(), null,
                Map.of("email", savedUser.getEmail(), "rollNumber", member.getRollNumber()));
        return new CommonDtos.MessageResponse(
                "Registration submitted. A librarian will approve your membership shortly.");
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request, String ip) {
        String email = request.email().trim().toLowerCase();
        rateLimiter.check(email, ip);
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            rateLimiter.fail(email, ip);
            throw ApiException.unauthorized("Email or password is incorrect");
        }
        if (user.getStatus() == UserStatus.PENDING) {
            throw ApiException.forbidden("Your membership is awaiting librarian approval");
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("This account is suspended. Please contact the library desk.");
        }
        rateLimiter.success(email, ip);
        return issueTokens(user);
    }

    @Transactional
    public AuthDtos.AuthResponse refresh(AuthDtos.RefreshRequest request) {
        try {
            Claims claims = jwtService.parse(request.refreshToken());
            if (!jwtService.isTokenOfType(claims, JwtService.TYPE_REFRESH)) {
                throw ApiException.unauthorized("That is not a refresh token");
            }
            User user = userRepository.findById(Long.valueOf(claims.getSubject()))
                    .orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
            if (!user.isActive()) {
                throw ApiException.unauthorized("Account is not active");
            }
            return issueTokens(user);
        } catch (JwtException | IllegalArgumentException ex) {
            throw ApiException.unauthorized("Refresh token is invalid or expired. Please sign in again.");
        }
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserSummary me() {
        User user = currentUserService.requireUser();
        MemberProfile member = memberProfileRepository.findByUser_Id(user.getId()).orElse(null);
        return Mappers.user(user, member);
    }

    @Transactional
    public CommonDtos.MessageResponse changePassword(AuthDtos.ChangePasswordRequest request) {
        User user = currentUserService.requireUser();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record("PASSWORD_CHANGED", "User", user.getId(), null, null);
        return new CommonDtos.MessageResponse("Password updated");
    }

    private AuthDtos.AuthResponse issueTokens(User user) {
        MemberProfile member = memberProfileRepository.findByUser_Id(user.getId()).orElse(null);
        return new AuthDtos.AuthResponse(jwtService.createAccessToken(user), jwtService.createRefreshToken(user),
                jwtService.accessTokenSeconds(), Mappers.user(user, member));
    }
}
