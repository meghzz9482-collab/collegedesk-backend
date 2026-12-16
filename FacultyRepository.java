package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface FacultyRepository extends BaseRepository<Faculty> {
    Optional<Faculty> findByUserId(Long userId);
    Optional<Faculty> findByEmployeeCodeIgnoreCase(String code);
    boolean existsByEmployeeCodeIgnoreCase(String code);
}
