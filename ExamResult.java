package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class ExamResult extends BaseEntity {
    @ManyToOne(optional = false) private Exam exam;
    @ManyToOne(optional = false) private Student student;
    private Double marks;
    private String grade;
}
