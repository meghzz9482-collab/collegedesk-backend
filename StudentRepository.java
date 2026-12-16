package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface StudentRepository extends BaseRepository<Student> {
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findByUsnIgnoreCase(String usn);
    boolean existsByUsnIgnoreCase(String usn);
    long countBySectionId(Long sectionId);
}
