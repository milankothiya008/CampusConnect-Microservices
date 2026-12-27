# F05b — Admin lists, user stats, user picker (user-service)

> Status: **IMPLEMENTED** on branch `feature/F05b-admin-lists`, 2026-12-28.
> SRS: R2.3 (account list filters), R2.4 (faculty list), R2.5 (admin overview, the users part), R3.1 · R4.1 · R4.8 (pickers in club forms), S9 (privacy).
> This completes user-service. Left for later: the clubs each faculty mentors (club-service) and `/internal/v1/users?ids=` (after F09).

## Think first
1. The admin wants "deactivated CE faculty". With 4 optional filters, how many derived method names would you need?
2. A student picks a mentor for a new club. Which accounts must never appear in that list?
3. The picker accepts a full email. Why not part of an email?
4. The dashboard shows "1,850 students". Should we store that number or count it each time?

Compare with D1–D4.

---

## 1. Endpoints
| Method and path | Who | Answer |
|---|---|---|
| `GET /api/v1/admin/users?search=&role=&department=&active=&page=&size=` | admin | page of accounts; every filter is optional, all are combined with AND |
| `GET /api/v1/admin/stats/users` | admin | `{total, students, faculty, deactivated, joinedLast24Hours}` |
| `GET /api/v1/users?name=&email=&role=&department=&page=&size=` | signed-in | page of public profiles (the picker) |

- `role`: `STUDENT` or `FACULTY`; the admin list also accepts `ADMIN`. Any other value → 400 `INVALID_PARAMETER`.
- `department`: repeat it or use commas, in any case: `?department=CE&department=it` = `?department=CE,IT`.
- `active`: `true` or `false`.

## 2. Decisions

**D1 — The faculty list is a filter, not an endpoint (R2.4).**
- Options:
  - (a) `GET /api/v1/admin/faculty`, as in the monolith.
  - (b) `GET /api/v1/admin/users?role=FACULTY`.
- Choice: **(b)**. It's the same list, with the same search and paging, and there's one endpoint fewer to secure and test.
- "With the clubs each one mentors": clubs belong to club-service. The admin page will ask club-service once, with the faculty ids. user-service still calls no other service.

**D2 — One search method for every filter.**
- Derived method names can't express optional filters: 4 filters would need 16 methods.
- `UserFilter` (a record with a builder) holds what to match. A `null` field means "don't filter on this".
- `UserSearchRepositoryImpl.search` adds one condition per filter, with plain `if`s (`MongoTemplate` + `Criteria`). Spring Data finds the class by its `Impl` name and adds `search` to `UserRepository`. This is a *repository fragment*.
- The shared rules live there, once:
  - text always goes through `Pattern.quote` (F04 D4);
  - emails are compared in lower case and department codes in upper case, as they are stored.
- The admin list and the picker both use it. The two old `@Query` searches are gone.

**D3 — The picker (R3.1, R4.1, R4.8, S9).**
- It only returns active students and faculty. The admin can't be picked: `role=ADMIN` → 400, and `email=admin@…` finds nothing.
- `department` narrows the list to the club's departments (R4.1 president, R4.8 mentor). club-service will still check again when the form is sent: a picker helps the user, it is not security.
- Email:
  - `email=` must match a **full** address exactly, and `name=` matches names only. The answer never contains an email.
  - The monolith matched part of an email and showed it, so typing `24ce` listed a whole CE batch with their addresses.
  - An exact match only confirms an address the user already knows. University emails follow the roll number, so one address is not a secret.
- The picker needs a name (at least 2 letters) or an email.

**D4 — Stats are counted on each request (R2.5).**
- 4 count queries, with no stored counter that could drift and nothing cached, so any instance can answer.
- Only students and faculty that aren't deleted are counted, so the admin account isn't. `total = students + faculty`. `joinedLast24Hours` uses `created_at`.
- The counts are not one snapshot: a registration between two counts can make them differ by one. That's fine for a dashboard.
- The full R2.5 overview: the admin page calls `/api/v1/admin/stats/users` now, and later `/clubs`, `/events` and `/emails`, each from its own service.

**D5 — Index `{role, is_active}`.**
- The stats and the picker filter by role (and status). With this index MongoDB reads only the entries for that role instead of every user.

## 3. Tests (7 new; 140 in user-service)
- `UserAccountAdminTest` (+1, and 2 more checks): each filter alone, filters combined, `department` in any case and repeated, `role=ADMIN`; `role=PRINCIPAL` and `active=maybe` → 400.
- `UserStatsTest` (2): the counts, without the admin and deleted accounts, and joined in the last 24 hours; a student gets 403, no token gets 401.
- `PeoplePickerTest` (4):
  - role and departments (repeated, with commas), an unknown department;
  - a full email finds one person with no email in the answer; part of an email, a name that looks like an email and a deactivated account find nothing;
  - the admin is never found;
  - no name or email → 400; an unknown role → 400.
