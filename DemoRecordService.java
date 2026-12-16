package com.collegedesk.service;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.Grades;
import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Fills a student's portal with sample data for demonstrations. Only adds what is missing. */
@Service
@RequiredArgsConstructor
public class DemoRecordService {
    private final StudentRepository students;
    private final SubjectRepository subjects;
    private final AttendanceRepository attendance;
    private final ExamRepository exams;
    private final ExamResultRepository results;
    private final HallTicketRepository hallTickets;
    private final FeePaymentRepository fees;
    private final Random rnd = new Random();

    @Transactional
    public Map<String, Integer> generate(Long userId) {
        Student s = students.findByUserId(userId).orElseThrow(() -> ApiException.badRequest("This user is not a student"));
        if (s.getDepartment() == null) throw ApiException.badRequest("The student has no department");
        Long deptId = s.getDepartment().getId();

        List<Subject> subs = subjects.findAll(Sort.by("id")).stream()
                .filter(x -> x.getDepartment() != null && x.getDepartment().getId().equals(deptId)).toList();
        List<Exam> deptExams = exams.findAll(Sort.by("id")).stream()
                .filter(e -> e.getSubject() != null && e.getSubject().getDepartment() != null && e.getSubject().getDepartment().getId().equals(deptId)).toList();

        int att = 0, res = 0, ht = 0, fe = 0;
        if (attendance.countByStudentId(s.getId()) == 0 && !subs.isEmpty()) {
            for (int k = 0; k < 24; k++) {
                Attendance a = new Attendance();
                a.setStudent(s);
                a.setSubject(subs.get(k % subs.size()));
                a.setAttendanceDate(LocalDate.now().minusDays(k / 2 + 1L));
                a.setPresent(rnd.nextInt(100) < 85);
                attendance.save(a);
                att++;
            }
        }
        for (Exam e : deptExams) {
            if (!results.existsByExamIdAndStudentId(e.getId(), s.getId())) {
                ExamResult r = new ExamResult();
                r.setExam(e);
                r.setStudent(s);
                double marks = 40 + rnd.nextInt(56);
                r.setMarks(marks);
                r.setGrade(Grades.of(marks, e.getMaxMarks() == null ? 100 : e.getMaxMarks()));
                results.save(r);
                res++;
            }
        }
        int seat = 100 + rnd.nextInt(800);
        for (int i = 0; i < Math.min(2, deptExams.size()); i++) {
            Exam e = deptExams.get(i);
            if (!hallTickets.existsByExamIdAndStudentId(e.getId(), s.getId())) {
                HallTicket h = new HallTicket();
                h.setStudent(s);
                h.setExam(e);
                h.setSeatNumber("S" + (seat + i));
                h.setHallName("R-" + (101 + i));
                h.setIssuedOn(LocalDate.now());
                hallTickets.save(h);
                ht++;
            }
        }
        if (fees.countByStudentId(s.getId()) == 0) {
            String[] types = {"Tuition Fee", "Exam Fee", "Library & Lab Fee"};
            int[] amounts = {45000, 3500, 5000};
            for (int i = 0; i < types.length; i++) {
                FeePayment f = new FeePayment();
                f.setStudent(s);
                f.setFeeType(types[i]);
                f.setAmount(BigDecimal.valueOf(amounts[i]));
                f.setDueDate(LocalDate.now().plusDays(30L - 15L * i));
                if (i == 1) { f.setStatus("PAID"); f.setPaymentDate(LocalDate.now().minusDays(5)); f.setReference("TXN" + (2000 + rnd.nextInt(900))); }
                else f.setStatus("PENDING");
                fees.save(f);
                fe++;
            }
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("attendance", att);
        out.put("results", res);
        out.put("hallTickets", ht);
        out.put("fees", fe);
        return out;
    }
}
