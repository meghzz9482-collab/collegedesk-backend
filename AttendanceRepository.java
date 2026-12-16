package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface AttendanceRepository extends BaseRepository<Attendance> {
    long countByStudentId(Long studentId);
}
