package com.slms.web;

import com.slms.dto.CommonDtos;
import com.slms.dto.NotificationDtos;
import com.slms.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public CommonDtos.PageResponse<NotificationDtos.NotificationResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notificationService.myNotifications(page, size);
    }

    @GetMapping("/unread-count")
    public NotificationDtos.UnreadCount unread() {
        return new NotificationDtos.UnreadCount(notificationService.unreadCount());
    }

    @PutMapping("/{id}/read")
    public NotificationDtos.NotificationResponse markRead(@PathVariable Long id) {
        return notificationService.markRead(id);
    }

    @PutMapping("/read-all")
    public CommonDtos.MessageResponse markAll() {
        return new CommonDtos.MessageResponse(notificationService.markAllRead() + " notification(s) marked read");
    }
}
