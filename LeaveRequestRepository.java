package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface LeaveRequestRepository extends BaseRepository<LeaveRequest> {
    long countByStatus(String status);
}
