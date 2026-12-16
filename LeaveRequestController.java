package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.domain.LeaveRequest;
import com.collegedesk.domain.Notification;
import com.collegedesk.domain.Student;
import com.collegedesk.repository.LeaveRequestRepository;
import com.collegedesk.repository.NotificationRepository;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/leave-requests")
public class LeaveRequestController extends CrudController<LeaveRequest> {
    private static final Set<String> STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");
    private final NotificationRepository notifications;

    public LeaveRequestController(LeaveRequestRepository repo, CurrentUser me, NotificationRepository notifications) {
        super(repo, me);
        this.notifications = notifications;
    }

    @Override
    protected Specification<LeaveRequest> ownerSpec() { return ownedByStudent("student", "id"); }

    @Override
    protected void beforeSave(LeaveRequest e, boolean create) {
        if (me.isStudent()) {                       // students can only file their own, always PENDING
            if (!create || me.studentId() == null) throw ApiException.forbidden("Access denied");
            Student s = new Student();
            s.setId(me.studentId());
            e.setStudent(s);
            e.setStatus("PENDING");
        } else if (e.getStatus() == null) {
            e.setStatus("PENDING");
        }
        if (e.getStudent() == null || e.getStudent().getId() == null) throw ApiException.badRequest("student.id is required");
        if (e.getFromDate() == null || e.getToDate() == null || e.getToDate().isBefore(e.getFromDate()))
            throw ApiException.badRequest("Valid fromDate and toDate are required");
        if (!STATUSES.contains(e.getStatus())) throw ApiException.badRequest("Invalid status");
    }

    /** Faculty/admin approve or reject: PUT /leave-requests/{id}/status?value=APPROVED. The student is notified. */
    @PutMapping("/{id}/status")
    public ApiResponse<LeaveRequest> setStatus(@PathVariable Long id, @RequestParam String value) {
        String v = value.toUpperCase();
        if (!STATUSES.contains(v)) throw ApiException.badRequest("Invalid status");
        LeaveRequest l = find(id);
        l.setStatus(v);
        LeaveRequest saved = repo.save(l);
        if (saved.getStudent() != null && saved.getStudent().getUser() != null) {
            Notification n = new Notification();
            n.setRecipient(saved.getStudent().getUser());
            n.setTitle("Leave request " + v.toLowerCase());
            n.setMessage("Your leave from " + saved.getFromDate() + " to " + saved.getToDate() + " was " + v.toLowerCase() + ".");
            notifications.save(n);
        }
        audit.log("LEAVE_" + v, "LeaveRequest", id, null);
        return ApiResponse.ok("Status updated", saved);
    }
}
