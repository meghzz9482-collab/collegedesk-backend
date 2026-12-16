package com.collegedesk.service;

import com.collegedesk.domain.AuditLog;
import com.collegedesk.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/** Records who did what. Never stores passwords or request bodies, and never breaks the request if saving fails. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository repo;

    private static String cut(String s, int n) { return s == null ? null : (s.length() > n ? s.substring(0, n) : s); }

    public void record(String username, String role, String action, String entity, Long entityId, String detail) {
        try {
            AuditLog a = new AuditLog();
            a.setUsername(cut(username, 100));
            a.setRole(role);
            a.setAction(action);
            a.setEntityName(entity);
            a.setEntityId(entityId);
            a.setDetail(cut(detail, 500));
            repo.save(a);
        } catch (Exception e) {
            log.warn("Audit log failed: {}", e.getMessage());
        }
    }

    /** Uses the logged-in user from the session. */
    public void log(String action, String entity, Long entityId, String detail) {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        String user = null, role = null;
        if (a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken)) {
            user = a.getName();
            role = a.getAuthorities().stream().findFirst().map(g -> g.getAuthority().replace("ROLE_", "")).orElse(null);
        }
        record(user, role, action, entity, entityId, detail);
    }
}
