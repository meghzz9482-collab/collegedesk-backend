package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.controller.AuthDtos.*;
import com.collegedesk.domain.User;
import com.collegedesk.repository.FacultyRepository;
import com.collegedesk.repository.StudentRepository;
import com.collegedesk.repository.UserRepository;
import com.collegedesk.security.CurrentUser;
import com.collegedesk.service.AuditService;
import com.collegedesk.service.EmailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private static final int MAX_FAILED = 5;
    private static final int LOCK_MINUTES = 15;

    private final UserRepository users;
    private final StudentRepository students;
    private final FacultyRepository faculty;
    private final PasswordEncoder encoder;
    private final AccountService accounts;
    private final CurrentUser me;
    private final AuditService audit;
    private final EmailService emails;
    private final SecurityContextRepository contextRepo = new HttpSessionSecurityContextRepository();
    private final String dummyHash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("dummy-password");

    private static ApiException invalid() { return ApiException.unauthorized("Invalid credentials"); }

    /** identifier = username | email | USN (students) | employee code (faculty) */
    private Optional<User> resolve(String id) {
        return users.findByUsernameIgnoreCase(id)
                .or(() -> users.findByEmailIgnoreCase(id))
                .or(() -> students.findByUsnIgnoreCase(id).map(s -> s.getUser()))
                .or(() -> faculty.findByEmployeeCodeIgnoreCase(id).map(f -> f.getUser()));
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest req,
                                                  HttpServletRequest request, HttpServletResponse response) {
        String ident = req.identifier().trim();
        User user = resolve(ident).orElse(null);
        if (user == null) {                       // keep timing similar for unknown users
            encoder.matches(req.password(), dummyHash);
            audit.record(ident, null, "LOGIN_FAILED", "User", null, "unknown account");
            throw invalid();
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            audit.record(user.getUsername(), user.getRole().name(), "LOGIN_BLOCKED", "User", user.getId(), "account locked");
            throw invalid();
        }

        if (!encoder.matches(req.password(), user.getPassword())) {
            int n = user.getFailedAttempts() + 1;
            String detail = "wrong password";
            if (n >= MAX_FAILED) {
                user.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
                n = 0;
                detail = "wrong password; account locked for " + LOCK_MINUTES + " minutes";
                log.warn("Account locked for {} minutes: {}", LOCK_MINUTES, user.getUsername());
            }
            user.setFailedAttempts(n);
            users.save(user);
            audit.record(user.getUsername(), user.getRole().name(), "LOGIN_FAILED", "User", user.getId(), detail);
            throw invalid();
        }
        if (req.portal() != null && !req.portal().isBlank()
                && !user.getRole().name().equalsIgnoreCase(req.portal().trim())) throw invalid();
        if (!user.isActive()) {
            throw ApiException.forbidden(user.awaitingApproval()
                    ? "Your account is waiting for admin approval. You can sign in as soon as an administrator approves it."
                    : "Your account has been deactivated. Please contact the administrator.");
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        users.save(user);

        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(new UsernamePasswordAuthenticationToken(user.getUsername(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
        SecurityContextHolder.setContext(ctx);
        if (request.getSession(false) != null) request.changeSessionId();   // prevent session fixation
        else request.getSession(true);
        contextRepo.saveContext(ctx, request, response);

        audit.record(user.getUsername(), user.getRole().name(), "LOGIN", "User", user.getId(), null);
        return ApiResponse.ok("Login successful", accounts.profile(user));
    }

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<Map<String, Object>>> signup(@Valid @RequestBody RegisterRequest req) {
        User u = accounts.create(req, false);
        audit.record(u.getUsername(), u.getRole().name(), "SIGNUP", "User", u.getId(), null);
        String msg = u.isActive() ? "Registration successful" : "Registration submitted. Await admin approval before logging in.";
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(msg, accounts.profile(u)));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        User u = me.user().orElseThrow(() -> ApiException.unauthorized("Authentication required"));
        return ApiResponse.ok(accounts.profile(u));
    }

    @PutMapping("/profile")
    public ApiResponse<Map<String, Object>> profile(@Valid @RequestBody ProfileRequest req) {
        User u = me.user().orElseThrow(() -> ApiException.unauthorized("Authentication required"));
        Map<String, Object> out = accounts.updateProfile(u, req.fullName(), req.phone());
        audit.log("PROFILE_UPDATED", "User", u.getId(), null);
        return ApiResponse.ok("Profile updated", out);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        audit.log("LOGOUT", "User", me.userId(), null);
        HttpSession s = request.getSession(false);
        if (s != null) s.invalidate();
        SecurityContextHolder.clearContext();
        return ApiResponse.<Void>ok("Logged out", null);
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        User u = me.user().orElseThrow(() -> ApiException.unauthorized("Authentication required"));
        if (!encoder.matches(req.currentPassword(), u.getPassword())) throw ApiException.badRequest("Current password is incorrect");
        u.setPassword(encoder.encode(req.newPassword()));
        users.save(u);
        audit.log("PASSWORD_CHANGED", "User", u.getId(), null);
        return ApiResponse.<Void>ok("Password changed", null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgot(@Valid @RequestBody ForgotRequest req) {
        users.findByEmailIgnoreCase(req.email().trim()).ifPresent(u -> {
            String token = UUID.randomUUID().toString();
            u.setResetToken(token);
            u.setResetTokenExpiry(LocalDateTime.now().plusMinutes(30));
            users.save(u);
            emails.sendPasswordReset(u.getEmail(), token);
            audit.record(u.getUsername(), u.getRole().name(), "PASSWORD_RESET_REQUESTED", "User", u.getId(), null);
        });
        return ApiResponse.<Void>ok("If that email is registered, reset instructions have been sent", null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetRequest req) {
        User u = users.findByResetToken(req.token())
                .filter(x -> x.getResetTokenExpiry() != null && x.getResetTokenExpiry().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired reset token"));
        u.setPassword(encoder.encode(req.newPassword()));
        u.setResetToken(null);
        u.setResetTokenExpiry(null);
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        users.save(u);
        audit.record(u.getUsername(), u.getRole().name(), "PASSWORD_RESET", "User", u.getId(), null);
        return ApiResponse.<Void>ok("Password reset successful", null);
    }
}
