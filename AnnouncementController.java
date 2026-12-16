package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.domain.Announcement;
import com.collegedesk.domain.Notification;
import com.collegedesk.domain.Role;
import com.collegedesk.repository.AnnouncementRepository;
import com.collegedesk.repository.NotificationRepository;
import com.collegedesk.repository.UserRepository;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/announcements")
public class AnnouncementController extends CrudController<Announcement> {
    private static final Set<String> AUDIENCES = Set.of("ALL", "STUDENTS", "FACULTY");
    private final UserRepository users;
    private final NotificationRepository notifications;

    public AnnouncementController(AnnouncementRepository repo, CurrentUser me, UserRepository users, NotificationRepository notifications) {
        super(repo, me);
        this.users = users;
        this.notifications = notifications;
    }

    /** Students only see announcements addressed to ALL or STUDENTS. */
    @Override
    protected Specification<Announcement> ownerSpec() {
        if (!me.isStudent()) return null;
        return (root, q, cb) -> root.get("audience").in("ALL", "STUDENTS");
    }

    @Override
    protected void beforeSave(Announcement a, boolean create) {
        if (a.getAudience() == null) a.setAudience("ALL");
        a.setAudience(a.getAudience().toUpperCase());
        if (!AUDIENCES.contains(a.getAudience())) throw ApiException.badRequest("audience must be ALL, STUDENTS or FACULTY");
        if (a.getCreatedAt() == null) a.setCreatedAt(LocalDateTime.now());
        if (a.getPostedBy() == null) a.setPostedBy(me.user().orElse(null));
    }

    /** A new announcement sends a notification to everyone in its audience (except the poster). */
    @Override
    protected void afterSave(Announcement a, boolean create) {
        if (!create) return;
        final String aud = a.getAudience();
        final Long self = me.userId();
        List<Notification> out = users.findAll().stream()
                .filter(u -> u.isActive() && !u.getId().equals(self))
                .filter(u -> switch (aud) {
                    case "STUDENTS" -> u.getRole() == Role.STUDENT;
                    case "FACULTY" -> u.getRole() == Role.FACULTY;
                    default -> u.getRole() != Role.ADMIN;
                })
                .map(u -> {
                    Notification n = new Notification();
                    n.setRecipient(u);
                    n.setTitle("New announcement");
                    n.setMessage(a.getTitle());
                    return n;
                }).toList();
        notifications.saveAll(out);
    }
}
