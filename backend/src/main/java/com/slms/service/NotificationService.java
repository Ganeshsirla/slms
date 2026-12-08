package com.slms.service;

import com.slms.domain.entity.Notification;
import com.slms.domain.entity.User;
import com.slms.domain.enums.NotificationType;
import com.slms.domain.enums.Role;
import com.slms.domain.enums.UserStatus;
import com.slms.dto.CommonDtos;
import com.slms.dto.NotificationDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.NotificationRepository;
import com.slms.repository.UserRepository;
import com.slms.security.CurrentUserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final MailService mailService;

    public NotificationService(NotificationRepository repository, UserRepository userRepository,
                               CurrentUserService currentUserService, MailService mailService) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.mailService = mailService;
    }

    /** In-app record plus (optional) email. Never fails the caller's transaction. */
    public void notify(User user, NotificationType type, String message) {
        if (user == null) {
            return;
        }
        repository.save(new Notification(user, type, message));
        mailService.send(user.getEmail(), subjectFor(type), message);
    }

    public void notifyStaff(NotificationType type, String message) {
        List<User> staff = userRepository.findByRoleAndStatus(Role.LIBRARIAN, UserStatus.ACTIVE);
        staff.forEach(user -> notify(user, type, message));
    }

    @Transactional(readOnly = true)
    public CommonDtos.PageResponse<NotificationDtos.NotificationResponse> myNotifications(int page, int size) {
        Long userId = currentUserService.requireUser().getId();
        Page<Notification> result = repository.findByUser_IdOrderByCreatedAtDesc(userId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return CommonDtos.PageResponse.of(result, Mappers::notification);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return repository.countByUser_IdAndReadAtIsNull(currentUserService.requireUser().getId());
    }

    @Transactional
    public NotificationDtos.NotificationResponse markRead(Long id) {
        Long userId = currentUserService.requireUser().getId();
        Notification notification = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("That notification belongs to another account");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
        }
        return Mappers.notification(repository.save(notification));
    }

    @Transactional
    public int markAllRead() {
        Long userId = currentUserService.requireUser().getId();
        List<Notification> unread = repository.findByUser_IdAndReadAtIsNull(userId);
        LocalDateTime now = LocalDateTime.now();
        unread.forEach(n -> n.setReadAt(now));
        repository.saveAll(unread);
        return unread.size();
    }

    private String subjectFor(NotificationType type) {
        return switch (type) {
            case ACCOUNT_APPROVED -> "Your library membership is active";
            case RESERVATION_AVAILABLE -> "A book you reserved is ready";
            case RESERVATION_EXPIRED -> "Your reservation hold expired";
            case DUE_SOON -> "Library book due soon";
            case OVERDUE -> "Overdue library book";
            case FINE_ADDED -> "A library fine was added";
            case FINE_SETTLED -> "Library fine settled";
            case LOAN_ISSUED -> "Book issued";
            case NUDGE -> "A reminder from the library";
        };
    }
}
