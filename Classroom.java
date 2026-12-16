package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Classroom extends BaseEntity {
    @Column(nullable = false, unique = true) private String roomNumber;
    private String building;
    private Integer capacity;
}
