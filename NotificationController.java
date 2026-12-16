package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.domain.Notification;
import com.collegedesk.repository.NotificationRepository;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController extends CrudController<Notification> {
    public NotificationController(NotificationRepository repo, CurrentUser me) { super(repo, me); }

    /** Everyone but admin sees only notifications addressed to them. */
    @Override
    protected Specification<Notification> ownerSpec() { return ownedByUser("recipient", "id"); }

    @Override
    protected void beforeSave(Notification n, boolean create) {
        if (n.getRecipient() == null || n.getRecipient().getId() == null) throw ApiException.badRequest("recipient.id is required");
    }

    /** Any user can mark one of their own notifications as read. */
    @PatchMapping("/{id}/seen")
    public ApiResponse<Notification> seen(@PathVariable Long id) {
        Notification n = find(id);
        n.setSeen(true);
        return ApiResponse.ok("Marked as seen", repo.save(n));
    }

    /** Marks all of the caller's own notifications as read. */
    @PatchMapping("/read-all")
    public ApiResponse<Integer> readAll() {
        Long uid = me.userId();
        Specification<Notification> mine = (root, q, cb) -> cb.equal(root.get("recipient").get("id"), uid);
        List<Notification> list = repo.findAll(mine);
        list.forEach(n -> n.setSeen(true));
        repo.saveAll(list);
        return ApiResponse.ok("All marked as read", list.size());
    }
}
