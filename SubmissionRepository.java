package com.collegedesk.repository;

import com.collegedesk.domain.Submission;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends BaseRepository<Submission> {
    List<Submission> findByStudentId(Long studentId);
    List<Submission> findByAssignmentId(Long assignmentId);
    Optional<Submission> findByAssignmentIdAndStudentId(Long assignmentId, Long studentId);
}
