package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class LeaveRequest extends BaseEntity {
    @ManyToOne(optional = false) private Student student;
    private LocalDate fromDate;
    private LocalDate toDate;
    @Column(length = 1000) private String reason;
    private String status = "PENDING";
    private LocalDateTime createdAt = LocalDateTime.now();
}
