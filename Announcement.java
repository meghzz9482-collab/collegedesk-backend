package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Announcement extends BaseEntity {
    @Column(nullable = false) private String title;
    @Column(length = 2000) private String message;
    private String audience = "ALL";
    @ManyToOne private User postedBy;
    private LocalDateTime createdAt = LocalDateTime.now();
}
