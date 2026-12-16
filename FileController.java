package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import com.collegedesk.service.AuditService;
import com.collegedesk.service.FileStorageService;
import com.collegedesk.service.FileStorageService.Stored;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/** Assignment submissions (students upload, faculty grade) and study materials (faculty upload, everyone downloads). */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FileController {
    private final SubmissionRepository submissions;
    private final MaterialRepository materials;
    private final AssignmentRepository assignments;
    private final SubjectRepository subjects;
    private final FileStorageService storage;
    private final CurrentUser me;
    private final AuditService audit;
    private final StudentRepository students;
    private final NotificationRepository notifications;

    private ResponseEntity<Resource> download(String stored, String original) {
        Resource r = storage.load(stored);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(original == null ? "file" : original, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(r);
    }

    // ---------------- submissions ----------------
    @PostMapping(value = "/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Submission>> submit(@RequestParam Long assignmentId, @RequestParam("file") MultipartFile file) {
        Long sid = me.studentId();
        if (sid == null) throw ApiException.forbidden("Only students can submit work");
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> ApiException.notFound("Assignment not found"));
        Student s = new Student();
        s.setId(sid);
        Submission sub = submissions.findByAssignmentIdAndStudentId(assignmentId, sid).orElseGet(Submission::new);
        String old = sub.getStoredName();
        Stored st = storage.save(file);
        sub.setAssignment(a);
        sub.setStudent(s);
        sub.setOriginalName(st.originalName());
        sub.setStoredName(st.storedName());
        sub.setSize(st.size());
        sub.setSubmittedAt(LocalDateTime.now());
        Submission saved = submissions.save(sub);
        storage.delete(old);                       // a re-submission replaces the earlier file
        audit.log("SUBMISSION_UPLOADED", "Submission", saved.getId(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Submitted", submissions.findById(saved.getId()).orElse(saved)));
    }

    @GetMapping("/submissions")
    public ApiResponse<List<Submission>> listSubmissions(@RequestParam(required = false) Long assignmentId) {
        List<Submission> out;
        if (me.isStudent()) {
            Long sid = me.studentId();
            out = sid == null ? List.of() : submissions.findByStudentId(sid);
            if (assignmentId != null) out = out.stream().filter(x -> x.getAssignment().getId().equals(assignmentId)).toList();
        } else {
            out = assignmentId != null ? submissions.findByAssignmentId(assignmentId) : submissions.findAll(Sort.by("id"));
        }
        return ApiResponse.ok(out);
    }

    @GetMapping("/submissions/{id}/download")
    public ResponseEntity<Resource> downloadSubmission(@PathVariable Long id) {
        Submission s = submissions.findById(id).orElseThrow(() -> ApiException.notFound("Submission not found"));
        if (me.isStudent() && !s.getStudent().getId().equals(me.studentId())) throw ApiException.notFound("Submission not found");
        return download(s.getStoredName(), s.getOriginalName());
    }

    @PutMapping("/submissions/{id}/grade")
    public ApiResponse<Submission> grade(@PathVariable Long id, @RequestParam Double marks, @RequestParam(required = false) String feedback) {
        Submission s = submissions.findById(id).orElseThrow(() -> ApiException.notFound("Submission not found"));
        Integer max = s.getAssignment().getMaxMarks();
        if (marks < 0 || (max != null && marks > max)) throw ApiException.badRequest("Marks must be between 0 and " + (max == null ? "the maximum" : max));
        s.setMarks(marks);
        s.setFeedback(feedback == null || feedback.isBlank() ? null : (feedback.length() > 500 ? feedback.substring(0, 500) : feedback));
        audit.log("SUBMISSION_GRADED", "Submission", id, null);
        return ApiResponse.ok("Graded", submissions.save(s));
    }

    // ---------------- study materials ----------------
    @PostMapping(value = "/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Material>> uploadMaterial(@RequestParam String title, @RequestParam(required = false) Long subjectId,
                                                                @RequestParam("file") MultipartFile file) {
        if (title == null || title.isBlank()) throw ApiException.badRequest("Title is required");
        Material m = new Material();
        m.setTitle(title.trim().length() > 200 ? title.trim().substring(0, 200) : title.trim());
        if (subjectId != null) m.setSubject(subjects.findById(subjectId).orElseThrow(() -> ApiException.badRequest("Subject not found")));
        m.setUploadedBy(me.user().orElse(null));
        Stored st = storage.save(file);
        m.setOriginalName(st.originalName());
        m.setStoredName(st.storedName());
        m.setSize(st.size());
        Material saved = materials.save(m);
        audit.log("MATERIAL_UPLOADED", "Material", saved.getId(), null);
        notifyStudents(saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Uploaded", saved));
    }

    /** Students of the subject's department (or all students for a general upload) get a notification. */
    private void notifyStudents(Material m) {
        Long deptId = m.getSubject() != null && m.getSubject().getDepartment() != null ? m.getSubject().getDepartment().getId() : null;
        List<Notification> out = students.findAll().stream()
                .filter(st -> st.getUser() != null && st.getUser().isActive())
                .filter(st -> m.getSubject() == null || (deptId != null && st.getDepartment() != null && deptId.equals(st.getDepartment().getId())))
                .map(st -> {
                    Notification n = new Notification();
                    n.setRecipient(st.getUser());
                    n.setTitle("New study material");
                    n.setMessage(m.getTitle() + (m.getSubject() != null ? " (" + m.getSubject().getName() + ")" : ""));
                    return n;
                }).toList();
        notifications.saveAll(out);
    }

    @GetMapping("/materials")
    public ApiResponse<List<Material>> listMaterials() {
        return ApiResponse.ok(materials.findAll(Sort.by(Sort.Direction.DESC, "id")));
    }

    @GetMapping("/materials/{id}/download")
    public ResponseEntity<Resource> downloadMaterial(@PathVariable Long id) {
        Material m = materials.findById(id).orElseThrow(() -> ApiException.notFound("Material not found"));
        return download(m.getStoredName(), m.getOriginalName());
    }

    @DeleteMapping("/materials/{id}")
    public ApiResponse<Void> deleteMaterial(@PathVariable Long id) {
        Material m = materials.findById(id).orElseThrow(() -> ApiException.notFound("Material not found"));
        boolean mine = m.getUploadedBy() != null && m.getUploadedBy().getId().equals(me.userId());
        if (!me.isAdmin() && !mine) throw ApiException.forbidden("You can only delete your own uploads");
        materials.delete(m);
        storage.delete(m.getStoredName());
        audit.log("MATERIAL_DELETED", "Material", id, null);
        return ApiResponse.<Void>ok("Deleted", null);
    }
}
