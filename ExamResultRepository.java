package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface ExamResultRepository extends BaseRepository<ExamResult> {
    boolean existsByExamIdAndStudentId(Long examId, Long studentId);
}
