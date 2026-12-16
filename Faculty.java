package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Faculty extends BaseEntity {
    @OneToOne(optional = false) @JoinColumn(unique = true) private User user;
    @Column(nullable = false, unique = true) private String employeeCode;
    @ManyToOne private Department department;
    private String designation;
    private String phone;
}
