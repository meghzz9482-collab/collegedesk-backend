package com.collegedesk.controller;

import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/calendar")
public class CalendarEntryController extends CrudController<CalendarEntry> {
    public CalendarEntryController(CalendarEntryRepository repo, CurrentUser me) { super(repo, me); }

}
