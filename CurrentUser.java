package com.collegedesk.security;

import com.collegedesk.domain.Role;
import com.collegedesk.domain.Student;
import com.collegedesk.domain.User;
import com.collegedesk.repository.StudentRepository;
import com.collegedesk.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Resolves the logged-in user (from the session) for ownership checks. */
@Component
@RequiredArgsConstructor
public class CurrentUser {
    private final UserRepository users;
    private final StudentRepository students;

    public Optional<User> user() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) return Optional.empty();
        return users.findByUsernameIgnoreCase(a.getName());
    }

    public Long userId() { return user().map(User::getId).orElse(null); }
    public boolean isAdmin() { return user().map(u -> u.getRole() == Role.ADMIN).orElse(false); }
    public boolean isStudent() { return user().map(u -> u.getRole() == Role.STUDENT).orElse(false); }
    public Long studentId() {
        return user().flatMap(u -> students.findByUserId(u.getId())).map(Student::getId).orElse(null);
    }
}
