# Backend web (Spring Boot REST API) — all functional modules

Objective: implement every backlog operation in `BackOffice-WEB` as REST endpoints consumed by the Next.js frontend.
Branch: `feature/backend-web` (from `developer`). Delivery: ask-on-risk. Test runner: `./mvnw -o test -Dtest=<Class>` from `BackOffice-WEB/`.

## Specs

- S1. User request (verbatim): "quiero que hagas todo el backed de la web segun la documentacion que tenemos y los liniamientos que ya establecimos".
- S2. Sources of truth: `document/PLAN_DE_IMPLEMENTACION.md` ("Definiciones acordadas"), rules `RN-XX` in `document/generador/contenido.py`, sequence diagrams `document/diagramas/*-ds-*.puml` / `*-dss-*.puml`, design classes `document/diagramas/07,08,09-*.puml`.
- S3. Frontend contract: every response uses `controller/ApiResponse` (`meta`, `data`, `errors`); the frontend (`../BACKOFFICE-ACADEMICO-ITEC-N-1-FRONTEND`) only consumes `/auth/login` today, the rest are mocks ("hay cosas que hay que corregir todavia o endpoint que no existen").
- S4. Conventions: layers `controller` → `service` (interface) + `service/impl` → `repository` → `model`; English identifiers, routes and messages; role checks with `@PreAuthorize` per operation; never expose entities (response records only, never the password).
- S5. Errors: `NotFoundException` 404, `ConflictException` 409, `BusinessRuleException` 400, `AccessDeniedException` 403.
- S6. Every changed value of attendance/grades/closures is audited through `AuditService`; reopenings require a reason (ADMIN/STAFF only).

## Tasks

| ID | Specs | Scope | Route | Status | Commit |
| --- | --- | --- | --- | --- | --- |
| T0 | S2-S6 | Shared foundation: repositories, exceptions, handler, CurrentUser, Authorizer, AuditService, PrerequisiteValidator | inline | done | foundation commit |
| T1 | S1-S5 | Users: `/users` (DS 23-27) | delegated (parallel) | done | |
| T2 | S1-S5 | Students, teachers, career enrollment: `/students`, `/teachers` (DS 12-13, 28-31, 35-38) | delegated (parallel) | done | |
| T3 | S1-S5 | Academic catalog: careers, study plans, semesters, time slots, subjects + prerequisites, commissions + schedules + teacher (DS 39-52) | delegated (parallel) | done | |
| T4 | S1-S6 | Enrollments and attendance (DS 14-17, 55-58, 66) | delegated (parallel) | done | |
| T5 | S1-S6 | Exams, grades, final records (DS 18-21, 59-63, 65) | delegated (parallel) | done | |
| T6 | S1-S5 | Reports, audit query, student academic situation (DS 70-78); CSV export only | delegated (parallel) | done | |

Route evidence: T1-T6 are independent units with disjoint edit surfaces, each several files and 100+ lines, launched together (Writer trigger a). Each runs in its own worktree because Maven's `target/` cannot be shared by parallel builds.

## Log

- L1 (2026-12-06, user): "quiero que lances sub agentes para trabajar en paralelo hasta 6 puede ser. quiero que hagas todo el backed de la web segun la documentacion que tenemos y los liniamientos que ya establecimos dudas?"
- L2 (2026-12-06, user): "D:\DESARROLLOS\ITEC\FINAL CARRERA\BACKOFFICE-ACADEMICO-ITEC-N-1-FRONTEND aca esta el front. igual hay cosas que hay que corregir todavia o endpoint que no existen pero ya tenes el front para que tengas todo el contexto"
- L3: Frontend uses only `POST /auth/login`; `lib/types.ts` is a generic template (credits, certificates/QR) that does not match the agreed rules, so routes and DTOs follow the documentation, not those types.
- L4: Scope cut: PDF/Excel export of the record book needs new dependencies and the plan says to confirm formats first; only CSV is built.
- L5: Seam fix after merging T1-T6: attendance close now sets RETAKE/REGULAR/PROMOTED via `CourseStatusCalculator` (nothing set REGULAR before, so no final could be taken); reopen undoes those three. `GlobalExceptionHandler` answers malformed/missing parameters with the envelope instead of Spring's default body with stack trace.
- L6: Verification: 218 unit/WebMvc tests green (`./mvnw -o test -Dtest='!BackofficeWebApplicationTests'`); smoke against the dev Docker MySQL: login + GET of users, students, teachers, careers, semesters, subjects, commissions, enrollments, audit-logs (with filters) return 200.
