package com.collegedesk.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Getter
@Setter
public class FeePayment extends BaseEntity {
    @ManyToOne(optional = false) private Student student;
    private String feeType;
    private BigDecimal amount;
    private LocalDate dueDate;
    private LocalDate paymentDate;
    private String status;
    private String reference;
    @JsonIgnore private String gatewayOrderId;
}
