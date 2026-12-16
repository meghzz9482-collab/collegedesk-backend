package com.collegedesk.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class Submission extends BaseEntity {
    @ManyToOne(optional = false) private Assignment assignment;
    @ManyToOne(optional = false) private Student student;
    private String originalName;
    @JsonIgnore private String storedName;
    private Long size;
    private LocalDateTime submittedAt = LocalDateTime.now();
    private Double marks;
    @Column(length = 500) private String feedback;
}
