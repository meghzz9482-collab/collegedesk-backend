package com.collegedesk.controller;

import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/attendance")
public class AttendanceController extends CrudController<Attendance> {
    public AttendanceController(AttendanceRepository repo, CurrentUser me) { super(repo, me); }

    @Override protected Specification<Attendance> ownerSpec() { return ownedByStudent("student", "id"); }
}
