package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Attendance extends BaseEntity {
    @ManyToOne(optional = false) private Student student;
    @ManyToOne(optional = false) private Subject subject;
    private LocalDate attendanceDate;
    private boolean present;
}
