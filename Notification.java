package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Notification extends BaseEntity {
    @ManyToOne(optional = false) private User recipient;
    private String title;
    @Column(length = 1000) private String message;
    private boolean seen;
    private LocalDateTime createdAt = LocalDateTime.now();
}
