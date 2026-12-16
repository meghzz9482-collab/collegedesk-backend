package com.collegedesk.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class Material extends BaseEntity {
    @Column(nullable = false) private String title;
    @ManyToOne private Subject subject;
    @ManyToOne private User uploadedBy;
    private String originalName;
    @JsonIgnore private String storedName;
    private Long size;
    private LocalDateTime uploadedAt = LocalDateTime.now();
}
