package com.slms.security;

import com.slms.domain.entity.MemberProfile;
import com.slms.domain.entity.User;
import com.slms.domain.enums.Role;
import com.slms.exception.ApiException;
import com.slms.repository.MemberProfileRepository;
import com.slms.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Single place that answers "who is calling?". Student-owned endpoints always
 * derive the member id from the token, never from a client-supplied parameter.
 */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;
    private final MemberProfileRepository memberProfileRepository;

    public CurrentUserService(UserRepository userRepository, MemberProfileRepository memberProfileRepository) {
        this.userRepository = userRepository;
        this.memberProfileRepository = memberProfileRepository;
    }

    public Optional<User> currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof User principal)) {
            return Optional.empty();
        }
        // Reload so role/status changes take effect without waiting for token expiry.
        return userRepository.findById(principal.getId());
    }

    public User requireUser() {
        return currentUser().orElseThrow(() -> ApiException.unauthorized("Please sign in to continue"));
    }

    public MemberProfile requireMember() {
        User user = requireUser();
        return memberProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> ApiException.forbidden("No library membership is linked to this account"));
    }

    public boolean isStaff() {
        return currentUser().map(u -> u.getRole() == Role.LIBRARIAN || u.getRole() == Role.ADMIN).orElse(false);
    }

    public Long idOrNull() {
        return currentUser().map(User::getId).orElse(null);
    }
}
