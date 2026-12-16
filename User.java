package com.collegedesk.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")   // "user" is reserved in H2/Postgres
@Getter
@Setter
public class User extends BaseEntity {
    @Column(nullable = false, unique = true) private String username;
    @Column(nullable = false, unique = true) private String email;
    @JsonIgnore @Column(nullable = false) private String password;
    private String fullName;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;
    private boolean active = true;
    @JsonIgnore private int failedAttempts;
    @JsonIgnore private LocalDateTime lockedUntil;
    @JsonIgnore private String resetToken;
    @JsonIgnore private LocalDateTime resetTokenExpiry;
    private LocalDateTime createdAt = LocalDateTime.now();
    /** true while a faculty sign-up is waiting for an admin (empty on rows created before this feature) */
    @JsonIgnore private Boolean pendingApproval = false;

    /** A faculty account that signed up and has not been approved yet. */
    public boolean awaitingApproval() {
        return !active && role == Role.FACULTY && !Boolean.FALSE.equals(pendingApproval);
    }
}
