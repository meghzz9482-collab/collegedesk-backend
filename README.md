# CollegeDesk Backend

Spring Boot 3.2 · Java 17 · H2 (file mode) · session-cookie auth · role-based access (ADMIN / FACULTY / STUDENT)

## Run
```bash
mvn spring-boot:run          # http://localhost:8080
# Swagger UI:  http://localhost:8080/swagger-ui.html
# H2 console:  http://localhost:8080/h2-console   (jdbc:h2:file:./data/collegedesk, user sa, empty password)
```
Reset the database: stop the app and delete the `data/` folder. Demo data is re-seeded on the next start
(`seed/DataInitializer.java`; each table is seeded only if empty; `Random(42)`).

## Demo logins
| Role    | Login (any of)                                              | Password     |
|---------|-------------------------------------------------------------|--------------|
| Admin   | `admin`, `admin@collegedesk.com`                            | `Admin@123`  |
| Faculty | `faculty1`, `john.smith@collegedesk.com`, `EMP001`          | `Faculty@123`|
| Student | `student1`, `alice.johnson@collegedesk.com`, `1CS22CS001A`  | `Student@123`|
`faculty1..12`, `student1..120` all follow the same pattern.

## Auth API  (`/api/v1/auth`)
| Endpoint | Notes |
|---|---|
| `POST /login` | `{identifier, password, portal}` - identifier = username / email / USN / employee code. portal = admin/faculty/student (optional). Sets `JSESSIONID`. |
| `POST /signup` | role STUDENT or FACULTY only. Faculty stay inactive until an admin approves. |
| `GET /me`, `POST /logout`, `POST /change-password` | need a session |
| `POST /forgot-password`, `POST /reset-password` | the reset token is **logged to the server console** (no mail server wired up) |

Failed logins: 5 wrong passwords lock the account for 15 minutes. All login failures return the same `Invalid credentials`.
Frontend must call with `fetch(url, { credentials: 'include' })`.

## Resources (`/api/v1/...`)
`departments courses sections subjects classrooms students faculty timetable attendance exams exam-results
fee-payments leave-requests events announcements calendar assignments hall-tickets notifications`

Each supports `GET /`, `GET /{id}`, `POST /`, `PUT /{id}`, `DELETE /{id}`.
- Pagination is opt-in: `GET /students?page=0&size=20&sort=id&dir=asc` returns `{content,page,size,totalElements,totalPages}`; without `page` you get the full list.
- Relations are sent as `{"department": {"id": 1}}`. PUT replaces the whole record.
- Students only ever see their own rows for students, attendance, exam-results, fee-payments, hall-tickets,
  leave-requests and notifications (and only ALL/STUDENTS announcements).
- Extras: `PUT /leave-requests/{id}/status?value=APPROVED|REJECTED`, `PATCH /notifications/{id}/seen`.

| Who | Can write |
|---|---|
| ADMIN | everything |
| FACULTY | attendance, exams, exam-results, assignments, announcements, leave-requests, notifications |
| STUDENT | `POST /leave-requests` only (status forced to PENDING, student forced to self) |

Admin (`/api/v1/admin`): `GET /users?role=&pending=`, `POST /users`, `PUT /users/{id}/approve`,
`PUT /users/{id}/active?value=`, `PUT /users/{id}/unlock`, `DELETE /users/{id}`, `GET /stats`.
(Create students/faculty through `POST /admin/users` so the login account and profile are made together.)

`GET /departments` is public (the sign-up form needs it before login).

Every response: `{ "success": bool, "message": "...", "data": ... }`.

## Deploying (Vercel frontend + hosted backend)
Environment variables (all optional locally):

| Var | Purpose |
|---|---|
| `PORT` | server port |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | e.g. `jdbc:postgresql://host:5432/db` (Postgres driver is included) |
| `CORS_ORIGINS` | exact frontend origin(s), e.g. `https://my-app.vercel.app` |
| `COOKIE_SAMESITE`, `COOKIE_SECURE` | for a frontend on a different site set `none` and `true` |
| `SEED` | `false` to skip demo data |
| `H2_CONSOLE` | `false` in production |

Cross-site cookies: the frontend (`*.vercel.app`) and backend (`*.onrender.com`) are different sites, so use
`COOKIE_SAMESITE=none` + `COOKIE_SECURE=true` + the exact origin in `CORS_ORIGINS`. Alternative: a Vercel rewrite that proxies `/api/*` to
the backend so the browser sees one origin and the defaults keep working. State-changing requests are also checked
against `CORS_ORIGINS` via the Origin header (`OriginCheckFilter`).

---
## What's new (v2)
| Feature | Where |
|---|---|
| Audit log of logins, creates/updates/deletes, approvals, payments | `service/AuditService`, `GET /admin/audit-logs` |
| Password-reset **email** (falls back to printing the link in the console) | `service/EmailService` |
| Profile update | `PUT /auth/profile` |
| Automatic notifications (new announcement, leave approved/rejected) | `AnnouncementController`, `LeaveRequestController`, `PATCH /notifications/read-all` |
| File upload: assignment submissions + study materials | `controller/FileController` (`/submissions`, `/materials`) |
| Online fee payment (demo or Razorpay) | `controller/PaymentController` (`/payments/*`) |
| Automated tests | `src/test/java/.../ApiSecurityTests.java` -> run `mvn test` |
| Docker image for hosting | `Dockerfile` |

### Hardening checklist before going public
1. Change the demo passwords (admin, faculty, students) or start with `SEED=false` and create real users.
2. Leave `H2_CONSOLE` off (it is off by default now) and use a hosted Postgres: set `DB_URL`, `DB_USER`, `DB_PASSWORD` (the Postgres driver is included).
3. Set `CORS_ORIGINS` to your exact frontend address; for a frontend on another site also set `COOKIE_SAMESITE=none` and `COOKIE_SECURE=true`.
4. Keep `PAYMENT_MODE=off` unless you set Razorpay keys (`demo` lets any student mark a fee paid without paying).
5. Uploaded files live in `./uploads` (or `UPLOAD_DIR`); on hosts with a temporary disk (Render free tier) they disappear on redeploy.

### Environment variables
| Variable | Purpose |
|---|---|
| `PAYMENT_MODE` | `off` (default), `demo` (simulated, for presentations), `razorpay` |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` | needed for `razorpay` mode |
| `FRONTEND_URL` | used in the reset-email link, e.g. `http://localhost:5500` |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true`, `MAIL_FROM` | turn on real email |
| `UPLOAD_DIR` | where uploaded files are stored |
| `SEED` | `false` = no demo data |

PowerShell example (demo payments + run):
```
$env:PAYMENT_MODE = "demo"
mvn spring-boot:run
```
Run the tests: `mvn test`.
