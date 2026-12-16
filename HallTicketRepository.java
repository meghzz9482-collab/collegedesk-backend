package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface HallTicketRepository extends BaseRepository<HallTicket> {
    boolean existsByExamIdAndStudentId(Long examId, Long studentId);
}
