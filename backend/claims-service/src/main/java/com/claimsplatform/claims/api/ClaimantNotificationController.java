package com.claimsplatform.claims.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.notification.NotificationQueryService;
import com.claimsplatform.claims.notification.NotificationView;
import com.claimsplatform.claims.query.PageResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/claimant/notifications")
public class ClaimantNotificationController {

    private final NotificationQueryService notifications;

    public ClaimantNotificationController(NotificationQueryService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public PageResponse<NotificationView> myNotifications(Actor actor,
                                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return notifications.forClaimant(actor, page, size);
    }
}
