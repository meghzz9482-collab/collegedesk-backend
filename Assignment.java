package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Assignment extends BaseEntity {
    @Column(nullable = false) private String title;
    @Column(length = 2000) private String description;
    @ManyToOne private Subject subject;
    @ManyToOne private Section section;
    @ManyToOne private Faculty faculty;
    private LocalDate dueDate;
    private Integer maxMarks;
}
