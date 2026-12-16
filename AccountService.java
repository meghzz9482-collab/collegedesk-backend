package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.controller.AuthDtos.RegisterRequest;
import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final UserRepository users;
    private final StudentRepository students;
    private final FacultyRepository faculty;
    private final DepartmentRepository departments;
    private final SectionRepository sections;
    private final PasswordEncoder encoder;
    private final FeePaymentRepository feePayments;
    private final NotificationRepository notifications;

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static Role parseRole(String s) {
        if (blank(s)) return Role.STUDENT;
        try { return Role.valueOf(s.trim().toUpperCase()); }
        catch (IllegalArgumentException e) { throw ApiException.badRequest("Invalid role"); }
    }

    /** Creates a user plus the student/faculty profile. Self sign-up can never create ADMIN. */
    @Transactional
    public User create(RegisterRequest r, boolean byAdmin) {
        Role role = parseRole(r.role());
        if (role == Role.ADMIN && !byAdmin) throw ApiException.badRequest("Role not allowed for sign-up");

        String email = r.email().trim().toLowerCase();
        String usn = blank(r.usn()) ? null : r.usn().trim().toUpperCase();
        String empCode = blank(r.employeeCode()) ? null : r.employeeCode().trim().toUpperCase();

        String username = r.username();
        if (blank(username)) {
            username = role == Role.STUDENT && usn != null ? usn.toLowerCase()
                    : role == Role.FACULTY && empCode != null ? empCode.toLowerCase()
                    : email.substring(0, email.indexOf('@'));
        }
        username = username.trim();

        if (users.existsByEmailIgnoreCase(email)) throw ApiException.badRequest("Email already registered");
        if (users.existsByUsernameIgnoreCase(username)) throw ApiException.badRequest("Username already taken");

        Department dept = null;
        if (role != Role.ADMIN) {
            if (r.departmentId() == null) throw ApiException.badRequest("departmentId is required");
            dept = departments.findById(r.departmentId()).orElseThrow(() -> ApiException.badRequest("Department not found"));
        }
        if (role == Role.STUDENT) {
            if (usn == null) throw ApiException.badRequest("USN is required for students");
            if (students.existsByUsnIgnoreCase(usn)) throw ApiException.badRequest("USN already registered");
        }
        if (role == Role.FACULTY) {
            if (empCode == null) throw ApiException.badRequest("Employee code is required for faculty");
            if (faculty.existsByEmployeeCodeIgnoreCase(empCode)) throw ApiException.badRequest("Employee code already registered");
        }

        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(r.fullName().trim());
        u.setPassword(encoder.encode(r.password()));
        u.setRole(role);
        u.setActive(byAdmin || role != Role.FACULTY);   // faculty self-signup waits for admin approval
        u.setPendingApproval(!byAdmin && role == Role.FACULTY);
        u = users.save(u);

        if (role == Role.STUDENT) {
            Student s = new Student();
            s.setUser(u); s.setUsn(usn); s.setDepartment(dept);
            s.setSemester(r.semester()); s.setPhone(r.phone());
            if (r.sectionId() != null) {
                s.setSection(sections.findById(r.sectionId()).orElseThrow(() -> ApiException.badRequest("Section not found")));
            }
            if (s.getSection() == null) {                    // no section chosen: use the least-filled section of the department
                Section auto = pickSection(dept);
                if (auto != null) {
                    s.setSection(auto);
                    if (auto.getSemester() != null) s.setSemester(auto.getSemester());
                }
            }
            onboard(students.save(s), u);
        } else if (role == Role.FACULTY) {
            Faculty f = new Faculty();
            f.setUser(u); f.setEmployeeCode(empCode); f.setDepartment(dept); f.setPhone(r.phone());
            faculty.save(f);
            if (!byAdmin) notifyAdmins(u, empCode);   // tell the admins a new faculty is waiting
        }
        return u;
    }

    /** Every active admin gets a notification that a faculty sign-up is waiting for approval. */
    private void notifyAdmins(User newUser, String employeeCode) {
        for (User a : users.findAll()) {
            if (a.getRole() == Role.ADMIN && a.isActive()) {
                Notification n = new Notification();
                n.setRecipient(a);
                n.setTitle("New faculty registration");
                n.setMessage(newUser.getFullName() + " (" + employeeCode + ") is waiting for your approval. Open Approval requests.");
                notifications.save(n);
            }
        }
    }

    private Section pickSection(Department d) {
        if (d == null) return null;
        return sections.findAll(Sort.by("id")).stream()
                .filter(x -> x.getDepartment() != null && x.getDepartment().getId().equals(d.getId()))
                .min(Comparator.comparingLong(x -> students.countBySectionId(x.getId())))
                .orElse(null);
    }

    /** A new student starts with the standard fee records and a welcome notification. */
    private void onboard(Student s, User u) {
        String[][] fees = {{"Tuition Fee", "45000"}, {"Exam Fee", "3500"}, {"Library & Lab Fee", "5000"}};
        for (int i = 0; i < fees.length; i++) {
            FeePayment f = new FeePayment();
            f.setStudent(s);
            f.setFeeType(fees[i][0]);
            f.setAmount(new BigDecimal(fees[i][1]));
            f.setDueDate(LocalDate.now().plusDays(30L - 15L * i));
            f.setStatus("PENDING");
            feePayments.save(f);
        }
        Notification n = new Notification();
        n.setRecipient(u);
        n.setTitle("Welcome to CollegeDesk");
        n.setMessage("Your account is ready. Your timetable, fees and announcements are on your dashboard.");
        notifications.save(n);
    }

    @Transactional
    public void delete(Long userId, Long actingUserId) {
        if (userId.equals(actingUserId)) throw ApiException.badRequest("You cannot delete your own account");
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        students.findByUserId(userId).ifPresent(students::delete);
        faculty.findByUserId(userId).ifPresent(faculty::delete);
        users.delete(u);
        users.flush();
    }

    @Transactional
    public Map<String, Object> updateProfile(User u, String fullName, String phone) {
        u.setFullName(fullName.trim());
        users.save(u);
        final String p = blank(phone) ? null : phone.trim();
        students.findByUserId(u.getId()).ifPresent(s -> { s.setPhone(p); students.save(s); });
        faculty.findByUserId(u.getId()).ifPresent(f -> { f.setPhone(p); faculty.save(f); });
        return profile(u);
    }

    public Map<String, Object> profile(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("email", u.getEmail());
        m.put("fullName", u.getFullName());
        m.put("role", u.getRole().name());
        m.put("active", u.isActive());
        m.put("pendingApproval", u.awaitingApproval());
        m.put("createdAt", u.getCreatedAt());
        students.findByUserId(u.getId()).ifPresent(s -> {
            m.put("studentId", s.getId());
            m.put("usn", s.getUsn());
            m.put("semester", s.getSemester());
            m.put("phone", s.getPhone());
            if (s.getDepartment() != null) { m.put("departmentId", s.getDepartment().getId()); m.put("departmentName", s.getDepartment().getName()); }
            if (s.getSection() != null) { m.put("sectionId", s.getSection().getId()); m.put("sectionName", s.getSection().getName()); }
        });
        faculty.findByUserId(u.getId()).ifPresent(f -> {
            m.put("facultyId", f.getId());
            m.put("employeeCode", f.getEmployeeCode());
            m.put("phone", f.getPhone());
            if (f.getDepartment() != null) { m.put("departmentId", f.getDepartment().getId()); m.put("departmentName", f.getDepartment().getName()); }
        });
        return m;
    }
}
