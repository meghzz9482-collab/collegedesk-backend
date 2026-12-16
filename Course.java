package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Course extends BaseEntity {
    @Column(nullable = false) private String name;
    @Column(nullable = false, unique = true) private String code;
    private Integer durationYears;
    @ManyToOne private Department department;
}
