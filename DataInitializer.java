package com.collegedesk.seed;

import com.collegedesk.common.Grades;
import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Single source of truth for demo data. Every step is idempotent (skipped when its table already
 * has rows) and uses a fixed Random(42) so a fresh database always looks the same.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final String[][] DEPTS = {
            {"Computer Science and Engineering", "CSE", "CS"},
            {"Information Science and Engineering", "ISE", "IS"},
            {"Electronics and Communication Engineering", "ECE", "EC"},
            {"Mechanical Engineering", "MECH", "ME"},
            {"Civil Engineering", "CIVIL", "CV"}};

    private static final String[] SUBJECTS = {   // 6 per department, in DEPTS order
            "Data Structures", "Operating Systems", "Database Management", "Computer Networks", "Software Engineering", "Algorithms",
            "Information Security", "Web Technologies", "Data Analytics", "Cloud Computing", "Machine Learning", "Mobile Computing",
            "Digital Signal Processing", "VLSI Design", "Embedded Systems", "Communication Systems", "Microwave Engineering", "Control Systems",
            "Thermodynamics", "Fluid Mechanics", "Machine Design", "Heat Transfer", "Manufacturing Processes", "Dynamics of Machines",
            "Structural Analysis", "Geotechnical Engineering", "Hydraulics", "Transportation Engineering", "Surveying", "Concrete Technology"};

    private static final String[] FIRST = {"Alice", "Bob", "Charlie", "Diana", "Ethan", "Fiona", "George", "Hannah", "Ivan", "Julia",
            "Kiran", "Lakshmi", "Manoj", "Nisha", "Omar", "Priya", "Rahul", "Sneha", "Tarun", "Uma"};
    private static final String[] LAST = {"Johnson", "Smith", "Patel", "Rao", "Kumar", "Reddy", "Sharma", "Nair", "Gupta", "Iyer", "Das", "Menon"};
    private static final String[][] FACULTY = {{"John", "Smith"}, {"Meera", "Krishnan"}, {"David", "Wilson"}, {"Anita", "Desai"},
            {"Suresh", "Babu"}, {"Emily", "Clark"}, {"Vikram", "Singh"}, {"Pooja", "Hegde"}, {"Arun", "Prakash"},
            {"Rebecca", "Thomas"}, {"Mohan", "Raj"}, {"Sunita", "Joshi"}};

    private final UserRepository users;
    private final DepartmentRepository departments;
    private final CourseRepository courses;
    private final SectionRepository sections;
    private final SubjectRepository subjects;
    private final ClassroomRepository classrooms;
    private final StudentRepository students;
    private final FacultyRepository faculty;
    private final TimetableEntryRepository timetable;
    private final AttendanceRepository attendance;
    private final ExamRepository exams;
    private final ExamResultRepository results;
    private final HallTicketRepository hallTickets;
    private final AssignmentRepository assignments;
    private final FeePaymentRepository fees;
    private final LeaveRequestRepository leaves;
    private final EventRepository events;
    private final AnnouncementRepository announcements;
    private final CalendarEntryRepository calendar;
    private final NotificationRepository notifications;
    private final PasswordEncoder encoder;

    @Value("${app.seed.enabled:true}")
    private boolean enabled;

    @Value("${app.seed.admin-password:Admin@123}")
    private String adminPassword;

    private final Random rnd = new Random(42);
    private final Map<String, String> hashes = new HashMap<>();

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) return;
        seedAdmin();
        seedDepartments();
        seedCourses();
        seedSections();
        seedSubjects();
        seedClassrooms();
        seedFaculty();
        seedStudents();
        seedTimetable();
        seedAttendance();
        seedExams();
        seedResults();
        seedHallTickets();
        seedAssignments();
        seedFees();
        seedLeaves();
        seedEvents();
        seedAnnouncements();
        seedCalendar();
        seedNotifications();
        log.info("Seed check complete. students={}, faculty={}, results={}", students.count(), faculty.count(), results.count());
    }

    // ---- helpers ---------------------------------------------------------------------
    private String hash(String raw) { return hashes.computeIfAbsent(raw, encoder::encode); }

    private User newUser(String username, String email, String fullName, Role role, String rawPassword) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setRole(role);
        u.setPassword(hash(rawPassword));
        u.setActive(true);
        return users.save(u);
    }

    private List<Department> depts() { return departments.findAll(Sort.by("id")); }

    private int deptIndex(Department d) {
        for (int i = 0; i < DEPTS.length; i++) if (DEPTS[i][1].equals(d.getCode())) return i;
        return 0;
    }

    private Map<Long, List<Subject>> subjectsByDept() {
        return subjects.findAll(Sort.by("id")).stream().collect(Collectors.groupingBy(s -> s.getDepartment().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private Map<Long, List<Faculty>> facultyByDept() {
        return faculty.findAll(Sort.by("id")).stream().collect(Collectors.groupingBy(f -> f.getDepartment().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private Map<Long, List<Student>> studentsByDept() {
        return students.findAll(Sort.by("id")).stream().collect(Collectors.groupingBy(s -> s.getDepartment().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    // ---- seed steps ------------------------------------------------------------------
    private void seedAdmin() {
        if (users.findByUsernameIgnoreCase("admin").isEmpty()) {
            newUser("admin", "admin@collegedesk.com", "System Administrator", Role.ADMIN, adminPassword);
        }
    }

    private void seedDepartments() {
        if (departments.count() > 0) return;
        for (String[] d : DEPTS) {
            Department x = new Department();
            x.setName(d[0]);
            x.setCode(d[1]);
            departments.save(x);
        }
    }

    private void seedCourses() {
        if (courses.count() > 0) return;
        for (Department d : depts()) {
            Course c = new Course();
            c.setName("B.E. in " + d.getName());
            c.setCode("BE-" + d.getCode());
            c.setDurationYears(4);
            c.setDepartment(d);
            courses.save(c);
        }
    }

    private void seedSections() {
        if (sections.count() > 0) return;
        List<Department> ds = depts();
        int[] deptOf = {0, 0, 1, 2, 3, 4};
        String[] names = {"A", "B", "A", "A", "A", "A"};
        for (int i = 0; i < 6; i++) {
            Section s = new Section();
            s.setName(names[i]);
            s.setSemester(5);
            s.setDepartment(ds.get(deptOf[i]));
            sections.save(s);
        }
    }

    private void seedSubjects() {
        if (subjects.count() > 0) return;
        List<Department> ds = depts();
        for (int d = 0; d < ds.size(); d++) {
            for (int j = 0; j < 6; j++) {
                Subject s = new Subject();
                s.setCode(ds.get(d).getCode() + (501 + j));
                s.setName(SUBJECTS[d * 6 + j]);
                s.setCredits(3 + (j % 2));
                s.setSemester(5);
                s.setDepartment(ds.get(d));
                subjects.save(s);
            }
        }
    }

    private void seedClassrooms() {
        if (classrooms.count() > 0) return;
        for (int i = 0; i < 12; i++) {
            Classroom c = new Classroom();
            c.setRoomNumber("R-" + (101 + i));
            c.setBuilding(i < 6 ? "Main Block" : "Annex Block");
            c.setCapacity(i % 3 == 0 ? 80 : 60);
            classrooms.save(c);
        }
    }

    private void seedFaculty() {
        if (faculty.count() > 0) return;
        List<Department> ds = depts();
        String[] designations = {"Professor", "Associate Professor", "Assistant Professor"};
        for (int i = 0; i < FACULTY.length; i++) {
            String first = FACULTY[i][0], last = FACULTY[i][1];
            User u = newUser("faculty" + (i + 1), (first + "." + last).toLowerCase() + "@collegedesk.com",
                    first + " " + last, Role.FACULTY, "Faculty@123");
            Faculty f = new Faculty();
            f.setUser(u);
            f.setEmployeeCode(String.format("EMP%03d", i + 1));
            f.setDepartment(ds.get(i % ds.size()));
            f.setDesignation(designations[i % 3]);
            f.setPhone("90" + (10000000 + rnd.nextInt(89999999)));
            faculty.save(f);
        }
    }

    private void seedStudents() {
        if (students.count() > 0) return;
        List<Section> secs = sections.findAll(Sort.by("id"));
        int[] seq = new int[DEPTS.length];
        for (int i = 0; i < 120; i++) {
            Section sec = secs.get(i % secs.size());
            Department d = sec.getDepartment();
            int di = deptIndex(d);
            seq[di]++;
            String first = FIRST[i % FIRST.length], last = LAST[(i / FIRST.length + i) % LAST.length];
            String email = i == 0 ? "alice.johnson@collegedesk.com"
                    : (first + "." + last + (i + 1)).toLowerCase() + "@collegedesk.com";
            User u = newUser("student" + (i + 1), email, first + " " + last, Role.STUDENT, "Student@123");
            Student s = new Student();
            s.setUser(u);
            s.setUsn(String.format("1CS22%s%03d%s", DEPTS[di][2], seq[di], sec.getName()));
            s.setDepartment(d);
            s.setSection(sec);
            s.setSemester(5);
            s.setPhone("98" + (10000000 + rnd.nextInt(89999999)));
            students.save(s);
        }
    }

    private void seedTimetable() {
        if (timetable.count() > 0) return;
        List<Section> secs = sections.findAll(Sort.by("id"));
        List<Classroom> rooms = classrooms.findAll(Sort.by("id"));
        Map<Long, List<Subject>> subj = subjectsByDept();
        Map<Long, List<Faculty>> fac = facultyByDept();
        DayOfWeek[] days = {DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY};
        List<TimetableEntry> out = new ArrayList<>();
        for (int si = 0; si < secs.size(); si++) {
            Section sec = secs.get(si);
            List<Subject> ss = subj.get(sec.getDepartment().getId());
            List<Faculty> ff = fac.get(sec.getDepartment().getId());
            for (int d = 0; d < days.length; d++) {
                for (int p = 0; p < 6; p++) {
                    int k = (p + d) % ss.size();
                    TimetableEntry t = new TimetableEntry();
                    t.setSection(sec);
                    t.setSubject(ss.get(k));
                    t.setFaculty(ff.get(k % ff.size()));
                    t.setClassroom(rooms.get((si * 2 + p) % rooms.size()));
                    t.setDayOfWeek(days[d]);
                    t.setStartTime(LocalTime.of(9, 0).plusHours(p));
                    t.setEndTime(LocalTime.of(10, 0).plusHours(p));
                    out.add(t);
                }
            }
        }
        timetable.saveAll(out);
    }

    private void seedAttendance() {
        if (attendance.count() > 0) return;
        Map<Long, List<Subject>> subj = subjectsByDept();
        List<Attendance> out = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (Student s : students.findAll(Sort.by("id"))) {
            List<Subject> ss = subj.get(s.getDepartment().getId());
            for (int k = 0; k < 8; k++) {
                Attendance a = new Attendance();
                a.setStudent(s);
                a.setSubject(ss.get(k % ss.size()));
                a.setAttendanceDate(today.minusDays(k + 1L));
                a.setPresent(rnd.nextInt(100) < 85);
                out.add(a);
            }
        }
        attendance.saveAll(out);
    }

    private void seedExams() {
        if (exams.count() > 0) return;
        LocalDate base = LocalDate.now().plusDays(14);
        int i = 0;
        for (Subject s : subjects.findAll(Sort.by("id"))) {
            Exam e = new Exam();
            e.setName("Internal Assessment 1");
            e.setSubject(s);
            e.setExamDate(base.plusDays(i % 6));
            e.setMaxMarks(100);
            e.setSemester(5);
            exams.save(e);
            i++;
        }
    }

    private void seedResults() {
        if (results.count() > 0) return;
        Map<Long, List<Student>> byDept = studentsByDept();
        List<ExamResult> out = new ArrayList<>();
        for (Exam e : exams.findAll(Sort.by("id"))) {
            for (Student s : byDept.getOrDefault(e.getSubject().getDepartment().getId(), List.of())) {
                ExamResult r = new ExamResult();
                r.setExam(e);
                r.setStudent(s);
                double marks = 35 + rnd.nextInt(66);
                r.setMarks(marks);
                r.setGrade(Grades.of(marks, e.getMaxMarks()));
                out.add(r);
            }
        }
        results.saveAll(out);
    }

    private void seedHallTickets() {
        if (hallTickets.count() > 0) return;
        Map<Long, List<Exam>> examsByDept = exams.findAll(Sort.by("id")).stream()
                .collect(Collectors.groupingBy(e -> e.getSubject().getDepartment().getId(), LinkedHashMap::new, Collectors.toList()));
        List<Classroom> rooms = classrooms.findAll(Sort.by("id"));
        List<HallTicket> out = new ArrayList<>();
        int n = 0;
        for (Student s : students.findAll(Sort.by("id"))) {
            List<Exam> es = examsByDept.get(s.getDepartment().getId());
            for (int k = 0; k < 2; k++) {
                HallTicket h = new HallTicket();
                h.setStudent(s);
                h.setExam(es.get(k));
                h.setSeatNumber("S" + String.format("%03d", ++n));
                h.setHallName(rooms.get(n % rooms.size()).getRoomNumber());
                h.setIssuedOn(LocalDate.now());
                out.add(h);
            }
        }
        hallTickets.saveAll(out);
    }

    private void seedAssignments() {
        if (assignments.count() > 0) return;
        Map<Long, List<Faculty>> fac = facultyByDept();
        Map<Long, Section> firstSection = new HashMap<>();
        for (Section s : sections.findAll(Sort.by("id"))) firstSection.putIfAbsent(s.getDepartment().getId(), s);
        int i = 0;
        for (Subject s : subjects.findAll(Sort.by("id"))) {
            Long dId = s.getDepartment().getId();
            List<Faculty> ff = fac.get(dId);
            Assignment a = new Assignment();
            a.setTitle(s.getName() + " - Assignment 1");
            a.setDescription("Solve the problem set for " + s.getName() + " and submit before the due date.");
            a.setSubject(s);
            a.setSection(firstSection.get(dId));
            a.setFaculty(ff.get(i % ff.size()));
            a.setDueDate(LocalDate.now().plusDays(7 + (i % 10)));
            a.setMaxMarks(20);
            assignments.save(a);
            i++;
        }
    }

    private void seedFees() {
        if (fees.count() > 0) return;
        String[] types = {"Tuition Fee", "Exam Fee", "Library & Lab Fee"};
        int[] amounts = {45000, 3500, 5000};
        List<FeePayment> out = new ArrayList<>();
        int ref = 1000;
        for (Student s : students.findAll(Sort.by("id"))) {
            for (int k = 0; k < types.length; k++) {
                FeePayment f = new FeePayment();
                f.setStudent(s);
                f.setFeeType(types[k]);
                f.setAmount(BigDecimal.valueOf(amounts[k]));
                f.setDueDate(LocalDate.now().plusDays(30L - k * 15L));
                boolean paid = rnd.nextInt(100) < 70;
                f.setStatus(paid ? "PAID" : "PENDING");
                if (paid) {
                    f.setPaymentDate(LocalDate.now().minusDays(rnd.nextInt(20)));
                    f.setReference("TXN" + (++ref));
                }
                out.add(f);
            }
        }
        fees.saveAll(out);
    }

    private void seedLeaves() {
        if (leaves.count() > 0) return;
        List<Student> all = students.findAll(Sort.by("id"));
        String[] reasons = {"Medical appointment", "Family function", "Sports tournament", "Hackathon participation", "Fever"};
        String[] statuses = {"PENDING", "APPROVED", "REJECTED"};
        for (int i = 0; i < 15; i++) {
            LeaveRequest l = new LeaveRequest();
            l.setStudent(all.get((i * 7) % all.size()));
            LocalDate from = LocalDate.now().plusDays(rnd.nextInt(10) - 3);
            l.setFromDate(from);
            l.setToDate(from.plusDays(1 + rnd.nextInt(3)));
            l.setReason(reasons[i % reasons.length]);
            l.setStatus(statuses[i % statuses.length]);
            leaves.save(l);
        }
    }

    private void seedEvents() {
        if (events.count() > 0) return;
        String[] titles = {"Tech Fest", "Annual Sports Day", "Hackathon", "Cultural Night", "Placement Drive", "Alumni Meet"};
        String[] venues = {"Main Auditorium", "Sports Ground", "Innovation Lab", "Open Air Theatre", "Seminar Hall", "Conference Hall"};
        for (int i = 0; i < titles.length; i++) {
            Event e = new Event();
            e.setTitle(titles[i]);
            e.setDescription(titles[i] + " organised for all departments. Everyone is welcome.");
            e.setEventDate(LocalDate.now().plusDays(10L + i * 9L));
            e.setVenue(venues[i]);
            e.setRegistrationDeadline(LocalDateTime.now().plusDays(5L + i * 9L));
            events.save(e);
        }
    }

    private void seedAnnouncements() {
        if (announcements.count() > 0) return;
        User admin = users.findByUsernameIgnoreCase("admin").orElse(null);
        String[] titles = {"Semester exam schedule released", "Fee payment deadline", "Faculty meeting on Friday",
                "Library timings extended", "Campus placement registration open", "Holiday notice"};
        String[] audiences = {"ALL", "STUDENTS", "FACULTY", "STUDENTS", "STUDENTS", "ALL"};
        for (int i = 0; i < titles.length; i++) {
            Announcement a = new Announcement();
            a.setTitle(titles[i]);
            a.setMessage(titles[i] + ". Please check the notice board and your dashboard for full details.");
            a.setAudience(audiences[i]);
            a.setPostedBy(admin);
            a.setCreatedAt(LocalDateTime.now().minusDays(i));
            announcements.save(a);
        }
    }

    private void seedCalendar() {
        if (calendar.count() > 0) return;
        String[][] rows = {
                {"Classes begin", "ACADEMIC"}, {"Internal Assessment 1", "EXAM"}, {"Republic Day", "HOLIDAY"},
                {"Project review", "ACADEMIC"}, {"Internal Assessment 2", "EXAM"}, {"Sports Day", "EVENT"},
                {"Semester end exams begin", "EXAM"}, {"Cultural Fest", "EVENT"}, {"Independence Day", "HOLIDAY"}, {"Result declaration", "ACADEMIC"}};
        for (int i = 0; i < rows.length; i++) {
            CalendarEntry c = new CalendarEntry();
            c.setTitle(rows[i][0]);
            c.setEntryType(rows[i][1]);
            c.setEntryDate(LocalDate.now().plusDays(i * 12L - 10));
            c.setDescription(rows[i][0] + " - academic calendar entry");
            calendar.save(c);
        }
    }

    private void seedNotifications() {
        if (notifications.count() > 0) return;
        List<User> targets = users.findAll(Sort.by("id")).stream()
                .filter(u -> u.getRole() == Role.ADMIN || u.getUsername().matches("(student|faculty)([1-9]|1[0-9]|20)")).toList();
        for (User u : targets) {
            Notification n = new Notification();
            n.setRecipient(u);
            n.setTitle("Welcome to CollegeDesk");
            n.setMessage("Your account is ready. Check announcements and your timetable.");
            notifications.save(n);
        }
    }
}
