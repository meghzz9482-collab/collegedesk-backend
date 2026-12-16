package com.collegedesk.controller;

import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/hall-tickets")
public class HallTicketController extends CrudController<HallTicket> {
    public HallTicketController(HallTicketRepository repo, CurrentUser me) { super(repo, me); }

    @Override protected Specification<HallTicket> ownerSpec() { return ownedByStudent("student", "id"); }
}
