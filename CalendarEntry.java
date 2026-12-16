package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class CalendarEntry extends BaseEntity {
    @Column(nullable = false) private String title;
    private LocalDate entryDate;
    private String entryType;
    @Column(length = 1000) private String description;
}
