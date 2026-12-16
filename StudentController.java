package com.collegedesk.controller;

import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController extends CrudController<Student> {
    public StudentController(StudentRepository repo, CurrentUser me) { super(repo, me); }

    @Override protected Specification<Student> ownerSpec() { return ownedByStudent("id"); }
}
