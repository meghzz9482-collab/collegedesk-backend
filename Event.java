package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Event extends BaseEntity {
    @Column(nullable = false) private String title;
    @Column(length = 2000) private String description;
    private LocalDate eventDate;
    private String venue;
    private LocalDateTime registrationDeadline;
}
