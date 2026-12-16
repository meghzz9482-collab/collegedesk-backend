package com.collegedesk.controller;

import com.collegedesk.common.ApiException;
import com.collegedesk.common.ApiResponse;
import com.collegedesk.domain.BaseEntity;
import com.collegedesk.repository.BaseRepository;
import com.collegedesk.security.CurrentUser;
import com.collegedesk.service.AuditService;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generic CRUD. Role gating lives in SecurityConfig; row-level scoping (students see only their
 * own records) is done by overriding {@link #ownerSpec()}. Every create/update/delete is audit-logged.
 *
 * GET list: no params = full list; ?page=0&size=20&sort=id&dir=asc = paged response.
 * PUT replaces the whole record (send every field, relations as {"id":..}).
 */
public abstract class CrudController<T extends BaseEntity> {
    protected final BaseRepository<T> repo;
    protected final CurrentUser me;
    @Autowired protected AuditService audit;

    protected CrudController(BaseRepository<T> repo, CurrentUser me) {
        this.repo = repo;
        this.me = me;
    }

    /** Row filter applied to every read for this caller; null = unrestricted. */
    protected Specification<T> ownerSpec() { return null; }

    /** Hook for validation / defaults before create (create=true) or update. */
    protected void beforeSave(T entity, boolean create) {}

    /** Hook after a successful save (e.g. send notifications). */
    protected void afterSave(T saved, boolean create) {}

    private String entityName() { return getClass().getSimpleName().split("\\$")[0].replace("Controller", ""); }

    // ---- scoping helpers -------------------------------------------------------------
    protected Specification<T> ownedByStudent(String... path) {
        if (!me.isStudent()) return null;
        Long sid = me.studentId();
        return (root, q, cb) -> sid == null ? cb.disjunction() : cb.equal(pathOf(root, path), sid);
    }

    protected Specification<T> ownedByUser(String... path) {
        if (me.isAdmin()) return null;
        Long uid = me.userId();
        return (root, q, cb) -> uid == null ? cb.disjunction() : cb.equal(pathOf(root, path), uid);
    }

    private static Path<Object> pathOf(Root<?> root, String[] p) {
        Path<Object> x = root.get(p[0]);
        for (int i = 1; i < p.length; i++) x = x.get(p[i]);
        return x;
    }

    protected T find(Long id) {
        Specification<T> idSpec = (root, q, cb) -> cb.equal(root.get("id"), id);
        Specification<T> scope = ownerSpec();
        return repo.findOne(scope == null ? idSpec : scope.and(idSpec))
                .orElseThrow(() -> ApiException.notFound("Record not found"));
    }

    // ---- endpoints -------------------------------------------------------------------
    @GetMapping
    public ApiResponse<Object> list(@RequestParam(required = false) Integer page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(defaultValue = "id") String sort,
                                    @RequestParam(defaultValue = "asc") String dir) {
        Specification<T> scope = ownerSpec();
        Sort s = Sort.by("desc".equalsIgnoreCase(dir) ? Sort.Direction.DESC : Sort.Direction.ASC, sort);
        if (page == null) return ApiResponse.<Object>ok(repo.findAll(scope, s));

        Page<T> p = repo.findAll(scope, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), s));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", p.getContent());
        body.put("page", p.getNumber());
        body.put("size", p.getSize());
        body.put("totalElements", p.getTotalElements());
        body.put("totalPages", p.getTotalPages());
        return ApiResponse.<Object>ok(body);
    }

    @GetMapping("/{id}")
    public ApiResponse<T> get(@PathVariable Long id) { return ApiResponse.ok(find(id)); }

    @PostMapping
    public ResponseEntity<ApiResponse<T>> create(@RequestBody T body) {
        body.setId(null);
        beforeSave(body, true);
        T saved = repo.save(body);
        afterSave(saved, true);
        audit.log("CREATE", entityName(), saved.getId(), null);
        T full = repo.findById(saved.getId()).orElse(saved);   // re-read so nested relations are fully populated
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Created", full));
    }

    @PutMapping("/{id}")
    public ApiResponse<T> update(@PathVariable Long id, @RequestBody T body) {
        find(id);
        body.setId(id);
        beforeSave(body, false);
        T saved = repo.save(body);
        afterSave(saved, false);
        audit.log("UPDATE", entityName(), id, null);
        return ApiResponse.ok("Updated", repo.findById(saved.getId()).orElse(saved));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        repo.delete(find(id));
        repo.flush();   // surface FK violations now so they map to a 409
        audit.log("DELETE", entityName(), id, null);
        return ApiResponse.<Void>ok("Deleted", null);
    }
}
