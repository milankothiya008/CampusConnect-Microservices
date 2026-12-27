# F04 — Admin: departments, batches, accounts (user-service)

> Status: **IMPLEMENTED** on branch `feature/F04-admin`, 2026-12-25.
> SRS: R2.1 (departments and batches), R2.3 (manage user accounts), S12 (audit log).
> R2.4 (faculty list) and the users part of R2.5 (stats) came in F05b; the mentored clubs and the other stats come with their services.

## Think first
1. Nobody may register as admin. So how does the first admin account come to exist?
2. An admin deactivates a student who is signed in on three devices. What must stop working, and how fast?
3. A department closes. What happens to its 300 existing students?
4. The admin searches for `.*`. What should come back?

Compare with D1–D4.

---

## 1. Endpoints (all `/api/v1/admin/**` need the ADMIN role)
| Method and path | Answer |
|---|---|
| `GET /api/v1/departments`, `GET /api/v1/batches` | any signed-in user: the active ones |
| `GET /api/v1/admin/departments`, `/batches` | all, also inactive |
| `POST /api/v1/admin/departments {code, name}` | 201; 409 `DEPARTMENT_ALREADY_EXISTS` |
| `PATCH /api/v1/admin/departments/{code} {name?, active?}` | 200; 404 `DEPARTMENT_NOT_FOUND` |
| `POST /api/v1/admin/batches {code, label?}`, `PATCH /api/v1/admin/batches/{code}` | the same for batches |
| `GET /api/v1/admin/users?search=&page=&size=` | page of accounts (no phone numbers); F05b adds `role`, `department`, `active` |
| `PATCH /api/v1/admin/users/{id}/status {active}` | 200; 409 `CANNOT_CHANGE_ADMIN` |
| `GET /api/v1/admin/audit-events?targetId=` | the audit log (F03 D5) |

## 2. Decisions

**D1 — The admin account is bootstrapped.**
- Options:
  - (a) A registration form for admins.
  - (b) A manual database insert.
  - (c) Created at startup from configuration.
- Choice: **(c)**.
- How:
  - `AdminAccountSeeder` creates `app.university.admin-email` with `ADMIN_INITIAL_PASSWORD` (12–72 characters, from `.env`) **only if the account doesn't exist**.
  - A restart never resets a password the admin has changed.
  - Two instances starting together: the unique email index lets one win.
  - No password configured: a warning, and no admin. A too-short password: the service refuses to start.
- Trade-off: the admin must change the password after the first sign-in (not forced yet).
- Note: the admin has no phone. The phone index is unique, so only one account may lack a phone, and the admin is that one.

**D2 — Departments and batches are found by their code.**
- The code is the one in every email (`24ceuog001`: batch `24`, department `CE`), so it **never changes**. Only the name or label and `active` can be edited.
- No delete: users refer to the code. Inactive means no new registrations only (R2.1). Existing members keep their accounts and can sign in (tested).
- The unique index decides duplicates (409), even under a race.

**D3 — Deactivating an account (R2.3).**
1. Set `is_active=false`. From this moment login and refresh are refused.
2. End every session (`endAllSessions`).
3. Write an audit entry: actor, `active` → `inactive`.
- Step 2 also puts every session in the ended-sessions list (F02 D10), so the gateway refuses **every access token at once** (401).
- Login with the **right** password then answers 403 `ACCOUNT_DISABLED` ("Contact the university admin"). A wrong password still gets `INVALID_CREDENTIALS`, so only the owner learns the account is deactivated.
- user-service itself also checks `is_active` on every request (`CurrentUserService`): 403 `ACCOUNT_DISABLED` at once, even without the gateway.
- The admin can't be deactivated: nobody could manage the system any more.

**D4 — Search.**
- Case-insensitive "contains" on name or email, paged (size capped at 100), sorted by name.
- The text goes through `Pattern.quote`, so `.*` is searched as text and can't be used to list everyone or as a slow-regex attack.
- Trade-off: a regex can't use an index, so it scans every user. That's fine for one university (thousands). A text or Atlas Search index would be needed for millions.

## 3. Tests (11)
- `AdminAccountTest` (2): created once, a restart keeps the changed password, audit entry; students get 403, anonymous gets 401.
- `UserAccountAdminTest` (5): search by name and email in any case, `.*` finds nothing, paging, no phone; deactivate → old access token 401 at once + refresh 401 + login with the right password 403 `ACCOUNT_DISABLED` + audit; reactivate, a repeat is a no-op, audit endpoint newest first; admin can't be deactivated; 404, missing `active`, `page=abc` → `INVALID_PARAMETER`, size capped at 100.
- `DepartmentBatchAdminTest` (4): create + visible to students + audit; duplicate, bad codes, unknown code; inactive department blocks registration but not its members; batches.
