package com.collegedesk.controller;

import com.collegedesk.domain.*;
import com.collegedesk.repository.*;
import com.collegedesk.security.CurrentUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/fee-payments")
public class FeePaymentController extends CrudController<FeePayment> {
    public FeePaymentController(FeePaymentRepository repo, CurrentUser me) { super(repo, me); }

    @Override protected Specification<FeePayment> ownerSpec() { return ownedByStudent("student", "id"); }
}
