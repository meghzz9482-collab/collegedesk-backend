package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Exam extends BaseEntity {
    @Column(nullable = false) private String name;
    @ManyToOne private Subject subject;
    private LocalDate examDate;
    private Integer maxMarks;
    private Integer semester;
}
