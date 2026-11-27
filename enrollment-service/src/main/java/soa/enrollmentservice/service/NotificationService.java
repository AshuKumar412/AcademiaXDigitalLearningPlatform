package soa.enrollmentservice.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import soa.enrollmentservice.exception.EnrollmentNotFoundException;
import soa.enrollmentservice.model.Notification;
import soa.enrollmentservice.repository.NotificationRepository;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public Notification createNotification(
            String userId,
            String title,
            String message,
            String type,
            String referenceKey) {

        if (userId == null || userId.isBlank()) {
            return null;
        }
        if (referenceKey != null && !referenceKey.isBlank()
                && notificationRepository.existsByReferenceKey(referenceKey)) {
            return null; // Deduplicate identical event notifications
        }

        Notification n = new Notification();
        n.setUserId(userId.trim());
        n.setTitle(title);
        n.setMessage(message);
        n.setType(type != null ? type.toUpperCase() : "STATUS_UPDATE");
        n.setReferenceKey(referenceKey);
        n.setRead(false);
        return notificationRepository.save(n);
    }

    public List<Notification> getMyNotifications() {
        Set<String> identities = resolveCurrentUserIdentities();
        if (identities.isEmpty()) {
            return List.of();
        }
        return notificationRepository.findByUserIdInOrderByCreatedAtDesc(identities);
    }

    public long getUnreadCount() {
        Set<String> identities = resolveCurrentUserIdentities();
        if (identities.isEmpty()) {
            return 0;
        }
        return notificationRepository.countByUserIdInAndIsReadFalse(identities);
    }

    @Transactional
    public Notification markAsRead(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Notification not found with id: " + id));

        Set<String> identities = resolveCurrentUserIdentities();
        boolean isOwner = identities.stream()
                .anyMatch(ident -> ident.equalsIgnoreCase(notification.getUserId()));

        if (!isOwner && !isCurrentUserAdmin()) {
            throw new AccessDeniedException("Cannot access or modify another user's notifications");
        }

        notification.setRead(true);
        return notificationRepository.save(notification);
    }

    @Transactional
    public int markAllAsRead() {
        Set<String> identities = resolveCurrentUserIdentities();
        if (identities.isEmpty()) {
            return 0;
        }
        List<Notification> list = notificationRepository.findByUserIdInOrderByCreatedAtDesc(identities);
        int updated = 0;
        for (Notification n : list) {
            if (!n.isRead()) {
                n.setRead(true);
                updated++;
            }
        }
        if (updated > 0) {
            notificationRepository.saveAll(list);
        }
        return updated;
    }

    private Set<String> resolveCurrentUserIdentities() {
        Set<String> ids = new LinkedHashSet<>();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            if (auth.getName() != null && !auth.getName().isBlank()) {
                ids.add(auth.getName());
            }
            if (auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                String claimUserId = claims.get("userId", String.class);
                Object claimId = claims.get("id");
                String username = claims.get("username", String.class);
                if (claimUserId != null && !claimUserId.isBlank()) ids.add(claimUserId);
                if (claimId != null) ids.add(String.valueOf(claimId));
                if (username != null && !username.isBlank()) ids.add(username);
            }
        }
        return ids;
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
