package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class HallTicket extends BaseEntity {
    @ManyToOne(optional = false) private Student student;
    @ManyToOne(optional = false) private Exam exam;
    private String seatNumber;
    private String hallName;
    private LocalDate issuedOn;
}
