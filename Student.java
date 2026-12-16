package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Student extends BaseEntity {
    @OneToOne(optional = false) @JoinColumn(unique = true) private User user;
    @Column(nullable = false, unique = true) private String usn;
    @ManyToOne private Department department;
    @ManyToOne private Section section;
    private Integer semester;
    private String phone;
}
