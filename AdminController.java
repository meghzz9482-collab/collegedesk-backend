package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.controller.AuthDtos.RegisterRequest;
import com.collegedesk.domain.AuditLog;
import com.collegedesk.domain.Role;
import com.collegedesk.domain.User;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import com.collegedesk.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserRepository users;
    private final AccountService accounts;
    private final CurrentUser me;
    private final AuditService audit;
    private final AuditLogRepository auditLogs;
    private final com.collegedesk.service.DemoRecordService demoRecords;
    private final StudentRepository students;
    private final FacultyRepository faculty;
    private final DepartmentRepository departments;
    private final CourseRepository courses;
    private final SectionRepository sections;
    private final SubjectRepository subjects;
    private final ClassroomRepository classrooms;
    private final ExamRepository exams;
    private final LeaveRequestRepository leaves;
    private final FeePaymentRepository fees;

    private User find(Long id) { return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found")); }

    /** Optional filters: role=STUDENT|FACULTY|ADMIN, pending=true (inactive faculty awaiting approval). */
    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(required = false) String role,
                                                       @RequestParam(required = false) Boolean pending) {
        Role r;
        try { r = role == null ? null : Role.valueOf(role.toUpperCase()); }
        catch (IllegalArgumentException e) { throw ApiException.badRequest("Invalid role"); }
        List<Map<String, Object>> out = users.findAll(Sort.by("id")).stream()
                .filter(u -> r == null || u.getRole() == r)
                .filter(u -> pending == null || pending == u.awaitingApproval())
                .map(accounts::profile).toList();
        return ApiResponse.ok(out);
    }

    @PostMapping("/users")
    public ResponseEntity<ApiResponse<Map<String, Object>>> create(@Valid @RequestBody RegisterRequest req) {
        User u = accounts.create(req, true);
        audit.log("USER_CREATED", "User", u.getId(), u.getRole().name());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("User created", accounts.profile(u)));
    }

    @PutMapping("/users/{id}/approve")
    public ApiResponse<Map<String, Object>> approve(@PathVariable Long id) {
        User u = find(id);
        u.setActive(true);
        u.setPendingApproval(false);
        audit.log("USER_APPROVED", "User", id, null);
        return ApiResponse.ok("User approved", accounts.profile(users.save(u)));
    }

    /** Rejects a sign-up that is waiting for approval: the account and its profile are deleted. */
    @DeleteMapping("/users/{id}/reject")
    public ApiResponse<Void> reject(@PathVariable Long id) {
        User u = find(id);
        if (!u.awaitingApproval()) throw ApiException.badRequest("Only requests that are waiting for approval can be rejected");
        accounts.delete(id, me.userId());
        audit.log("USER_REJECTED", "User", id, null);
        return ApiResponse.<Void>ok("Request rejected", null);
    }

    @PutMapping("/users/{id}/active")
    public ApiResponse<Map<String, Object>> active(@PathVariable Long id, @RequestParam boolean value) {
        User u = find(id);
        if (!value && u.getId().equals(me.userId())) throw ApiException.badRequest("You cannot deactivate your own account");
        u.setActive(value);
        u.setPendingApproval(false);
        audit.log(value ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", id, null);
        return ApiResponse.ok("Updated", accounts.profile(users.save(u)));
    }

    @PutMapping("/users/{id}/unlock")
    public ApiResponse<Map<String, Object>> unlock(@PathVariable Long id) {
        User u = find(id);
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        audit.log("USER_UNLOCKED", "User", id, null);
        return ApiResponse.ok("Account unlocked", accounts.profile(users.save(u)));
    }

    /** For demonstrations: adds sample attendance, results and hall tickets to a student who has none. */
    @PostMapping("/users/{id}/demo-records")
    public ApiResponse<Map<String, Integer>> demoRecords(@PathVariable Long id) {
        Map<String, Integer> out = demoRecords.generate(id);
        audit.log("DEMO_RECORDS", "User", id, out.toString());
        return ApiResponse.ok("Sample records added", out);
    }

    @DeleteMapping("/users/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        accounts.delete(id, me.userId());
        audit.log("USER_DELETED", "User", id, null);
        return ApiResponse.<Void>ok("User deleted", null);
    }

    /** Newest first. ?limit=500 (max 2000). */
    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditLog>> auditLogs(@RequestParam(defaultValue = "500") int limit) {
        int n = Math.min(Math.max(limit, 1), 2000);
        return ApiResponse.ok(auditLogs.findAll(PageRequest.of(0, n, Sort.by(Sort.Direction.DESC, "id"))).getContent());
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("students", students.count());
        m.put("faculty", faculty.count());
        m.put("admins", users.countByRole(Role.ADMIN));
        m.put("departments", departments.count());
        m.put("courses", courses.count());
        m.put("sections", sections.count());
        m.put("subjects", subjects.count());
        m.put("classrooms", classrooms.count());
        m.put("exams", exams.count());
        m.put("pendingFacultyApprovals", users.findAll().stream().filter(User::awaitingApproval).count());
        m.put("pendingLeaveRequests", leaves.countByStatus("PENDING"));
        m.put("pendingFees", fees.countByStatus("PENDING"));
        return ApiResponse.ok(m);
    }
}
