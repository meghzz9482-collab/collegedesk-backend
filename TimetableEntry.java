package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class TimetableEntry extends BaseEntity {
    @ManyToOne private Section section;
    @ManyToOne private Subject subject;
    @ManyToOne private Faculty faculty;
    @ManyToOne private Classroom classroom;
    @Enumerated(EnumType.STRING) private DayOfWeek dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
}
