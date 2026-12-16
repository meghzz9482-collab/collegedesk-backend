package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface FeePaymentRepository extends BaseRepository<FeePayment> {
    long countByStatus(String status);
    long countByStudentId(Long studentId);
}
