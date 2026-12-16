package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class AuditLog extends BaseEntity {
    private String username;
    private String role;
    private String action;
    private String entityName;
    private Long entityId;
    @Column(length = 500) private String detail;
    private LocalDateTime createdAt = LocalDateTime.now();
}
