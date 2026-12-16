package com.collegedesk.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class Section extends BaseEntity {
    @Column(nullable = false) private String name;
    private Integer semester;
    @ManyToOne private Department department;
}
