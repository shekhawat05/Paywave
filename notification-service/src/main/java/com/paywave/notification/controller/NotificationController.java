package com.paywave.notification.controller;

import com.paywave.common.web.GatewayHeaders;
import com.paywave.notification.dto.NotificationResponse;
import com.paywave.notification.service.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> mine(@RequestHeader(GatewayHeaders.USER_ID) Long userId) {
        return notificationService.forUser(userId);
    }
}
