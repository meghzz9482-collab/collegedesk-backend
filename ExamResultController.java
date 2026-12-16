package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.Grades;
import com.collegedesk.domain.Exam;
import com.collegedesk.domain.ExamResult;
import com.collegedesk.repository.ExamRepository;
import com.collegedesk.repository.ExamResultRepository;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exam-results")
public class ExamResultController extends CrudController<ExamResult> {
    private final ExamRepository exams;

    public ExamResultController(ExamResultRepository repo, ExamRepository exams, CurrentUser me) {
        super(repo, me);
        this.exams = exams;
    }

    @Override
    protected Specification<ExamResult> ownerSpec() { return ownedByStudent("student", "id"); }

    @Override
    protected void beforeSave(ExamResult e, boolean create) {
        if (e.getExam() == null || e.getExam().getId() == null || e.getStudent() == null || e.getStudent().getId() == null)
            throw ApiException.badRequest("exam.id and student.id are required");
        Exam exam = exams.findById(e.getExam().getId()).orElseThrow(() -> ApiException.badRequest("Exam not found"));
        int max = exam.getMaxMarks() == null ? 100 : exam.getMaxMarks();
        if (e.getMarks() == null || e.getMarks() < 0 || e.getMarks() > max)
            throw ApiException.badRequest("marks must be between 0 and " + max);
        e.setGrade(Grades.of(e.getMarks(), max));
    }
}
