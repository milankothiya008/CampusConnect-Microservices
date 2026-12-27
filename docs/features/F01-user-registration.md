# F01 — User Registration (user-service)

> Status: **IMPLEMENTED** on branch `feature/F01-registration`. Design approved 2026-12-24.
> Tasks A and B were done by Claude, at your request. See section 11 for what changed during implementation.
> SRS: R1.1 Student Registration, R1.2 Faculty Registration, R1.3 Email Verification, S1, S2, S10.

---

## Think first (answer these on paper BEFORE reading section 4)

1. The registration form sends `accountType: "FACULTY"`. Who should decide the user's role — the client or the server — and from what information?
2. Your app checks "does this email exist?" and then inserts the user. Two people submit the same email at the same moment. What happens?
3. Someone registers **your** university email before you do, with a password they chose. Later you receive a code in your inbox and type it in. Whose account is it now?
4. Verification touches Redis *and* MongoDB, and there is no transaction across both. In which order would you do the steps so that a crash at any point leaves no broken data?
5. Sending an email takes 2 seconds and sometimes fails. Should registration wait for it? What does the user see if it fails?

Compare your answers with D2, D6, D7, D8 and D10.

---

## 0. How every feature is built (the loop we repeat)

> Full process: [`docs/LEARNING-PLAYBOOK.md`](../LEARNING-PLAYBOOK.md) — think first → review → build on a branch → your turn → break it → walkthrough + debugger → quiz + concepts log.

1. **Design doc** (this file): scope → review of existing code → HLD → decisions with alternatives → LLD → API contract → tests.
2. You review and comment. We change the design, not the code, while it is still cheap.
3. I implement exactly what the doc says, in small commits.
4. Walkthrough: file by file, line by line, why each line exists.
5. You run it yourself (Postman / tests). Then the next feature.

**Why a design doc per feature (and not just code + explanation in chat)?**

| Option | Problem |
|---|---|
| Explain in chat only | Lost when the chat ends; nobody can see later *why* the code is like this. |
| Wiki / Google Doc | Drifts away from the code; not versioned with it. |
| **Markdown in the repo (chosen)** | Versioned with the code, reviewable in a pull request, and the reasons survive. This is the industry practice called **ADR — Architecture Decision Records**. |

---

## 1. Scope

**In scope**
- `POST register` — student or faculty signs up with a university email, mobile number and password.
- `POST verify-email` — the 6-digit code from the email activates the account.
- `POST resend-verification` — a new code.
- The groundwork this needs: role model, university email rules, departments and batches, error format, security fixes.

**Out of scope (later features)**
- Login, refresh, logout (F02) — only touched where the role model changes.
- Forgot / change password (F03) — but the one-time-code component is built **reusable** for it.
- Admin screens for departments and batches (F04). For now they are seeded.
- API gateway, Eureka, message broker (infrastructure phase).

---

## 2. Review of the existing code

### Keep — these are already good
- **OTP stored as HMAC hash in Redis**, never in plain text (`OtpService.hashOtp`).
- **Lua script for verification** — check + count attempts + delete is one atomic step, so parallel guesses cannot exceed the limit.
- **Refresh-token rotation with `findAndModify`** — atomic, only one concurrent refresh wins.
- BCrypt, Java records for DTOs, MapStruct, `@ConfigurationProperties`.

### Broken — found while reading
| # | Problem | Where | Impact |
|---|---|---|---|
| B1 | The FACULTY regex accepts **any** `@ddu.ac.in` address, and the client chooses `accountType` | `user-service.yml`, `AuthService.validateRegistrationEmail` | **A student can register as faculty** → privilege escalation (faculty approve clubs and events). |
| B2 | `/verify-email` and `/resend-otp` are not in `permitAll` | `SecurityConfig` | A new user has no token → 401/403. **The feature cannot work at all.** |
| B3 | `IllegalArgumentException` / `IllegalStateException` fall into the generic handler | `AuthService`, `OtpService`, `GlobalExceptionHandler` | "Wrong code" or "wait 60 s" come back as **500 Internal Server Error**. |
| B4 | Duplicate email returns `208 Already Reported` | `EmailAlreadyExistsException` | Wrong status (208 is WebDAV); should be 409. Also reveals which emails have accounts (SRS S10). |
| B5 | Department and batch are never derived from the email or checked; phone is not collected | `AuthService.register` | SRS R1.1 not met; users with inactive / unknown departments can sign up. |
| B6 | Email is sent **synchronously inside the request**, after the user is saved | `AuthService.register` → `EmailService` | Slow (1–3 s SMTP). If SMTP fails, the user is saved but gets an error, and the cooldown blocks a retry for 60 s. |
| B7 | Cooldown is "check, then set" (`hasKey` … `set`) | `OtpService.generateAndSendOtp` | Two parallel requests both pass the check → two emails. Classic **race condition (TOCTOU)**. |
| B8 | Unverified accounts live in the users collection with a password chosen by whoever registered first | design | **Account pre-hijacking** (explained in D7) and squatting of emails and phone numbers. |
| B9 | API contract differs from the React app: `otp` vs `code`, `/resend-otp` vs `/resend-verification`, bare DTOs vs `{success, message, data}` | controllers, DTOs | The existing frontend cannot switch to this service (Strangler migration blocked). |
| B10 | **Secrets are public** — see Step 0 below | config repos | Anyone can read the Gmail password and decrypt every `{cipher}` value. |

Also seen, fixed in F02 (login): refresh-token errors return 404; `UserNotFoundException` is not an `AppException` (→ 500); `SecretGenerator` with a `main` method lives in production code.

---

## Step 0 (urgent, before any feature): secrets

Both GitHub repos are **public** (checked: GitHub API returns 200 without login).

- `CampusConnect_config/user-service.yml` contains the **Gmail app password** and the **Redis password** in plain text.
- `config-server/src/main/resources/application.yml` contains the **`encrypt.key`**. With that key anyone can decrypt every `{cipher}` value → the **MongoDB URI (with its password), the JWT secret and the OTP HMAC secret** are effectively public.

**You must do (I cannot do this for you):**
1. Revoke the Gmail app password and create a new one.
2. Change the MongoDB Atlas database user's password.
3. Generate a new JWT secret, OTP HMAC secret, encrypt key and Redis password.
4. Optional: make both repos private. Rotation (1–3) is what actually protects you, because git history is public and may already have been copied.

**Decision S0 — where secrets live from now on**

| Option | Verdict |
|---|---|
| Plain text in config repo | ❌ what caused this. |
| `{cipher}` values in the repo, key in the config server's own file | ❌ the key sits next to the lock. |
| `{cipher}` values in the repo, key from an environment variable | ⚠️ works, but rotating a secret means re-encrypting and committing. |
| HashiCorp Vault / cloud secret manager | ⚠️ the professional end state, but heavy to run for a student project today. |
| **Environment variables, referenced as `${MAIL_PASSWORD}` in config (chosen)** | ✅ **12-Factor App, factor III "Config"**: secrets never enter git; locally they come from a git-ignored `.env`, in production from Railway's variables. Easy to rotate. A `.env.example` (no values) documents what is needed. We can move to Vault later without changing application code, because Spring resolves `${...}` from any property source. |

---

## 3. HLD — high-level design

### Where this feature sits today and later

```
 TODAY (F01)                                   LATER (infrastructure phase)
 ┌────────┐   HTTPS    ┌──────────────┐        ┌────────┐  ┌─────────────┐  ┌──────────────┐
 │ React  │──────────▶│ user-service │        │ React  │─▶│ api-gateway │─▶│ user-service │
 └────────┘            └──┬───┬───┬──┘        └────────┘  └─────────────┘  └──┬────┬──────┘
                          │   │   │                                           │    │ event "VerificationCodeIssued"
                    MongoDB Redis SMTP                                   MongoDB Redis   ▼
                    users   pending      (email via a port —                     ┌──────────────────────┐
                    depts   codes         swapped later, no                       │ notification-service │──▶ email
                    batches limits        change to business code)                └──────────────────────┘
```

### Flow: register → verify

```
 Student            user-service                      Redis                     MongoDB        Mail
   │ POST /register    │                                │                          │             │
   │──────────────────▶│ 1 validate fields              │                          │             │
   │                   │ 2 parse email → role, dept, batch                         │             │
   │                   │ 3 dept & batch active? ───────────────────────────────────▶│             │
   │                   │ 4 email already a real user? ─────────────────────────────▶│             │
   │                   │   yes → send "you already have an account" notice ─────────────────────▶│
   │                   │   no  → 5 hash password, store PendingRegistration ─▶│ TTL 30 min       │
   │                   │         6 issue 6-digit code (hash only) ───────────▶│ TTL 10 min       │
   │                   │         7 send code (async) ─────────────────────────────────────────────▶│
   │ 202 + cookie      │  same response in both cases (no account enumeration)                   │
   │◀──────────────────│                                │                          │             │
   │ POST /verify-email {email, code} + cookie          │                          │             │
   │──────────────────▶│ 8 check code atomically (Lua) ─▶│                          │             │
   │                   │ 9 create User (unique email index = final guard) ─────────▶│             │
   │                   │ 10 delete pending ─────────────▶│                          │             │
   │ 200 "verified"    │                                │                          │             │
   │◀──────────────────│                                │                          │             │
```

---

## 4. Decisions (each: options → choice → why → trade-off)

### D1 — Which service and feature first?
- **Options:** infrastructure first (Eureka/gateway) · placement-service (new code) · **user-service registration**.
- **Choice:** user-service registration.
- **Why:** every other service depends on *who the user is*; it needs no other service yet, so we learn one service in isolation; and refactoring existing code teaches more than writing fresh code because you can compare before/after. Infrastructure first would give you running servers with nothing to route.
- **Trade-off:** we run without a gateway for a while (the client calls the service directly).

### D2 — Role model: one `Role`, derived from the email
- **Today:** `AccountType` (sent by the client) + `GlobalRole` (`USER/MODERATOR/ADMIN`, always `USER`). Two sources of truth that can disagree, and the client-controlled one decides validation (bug B1).
- **Options:**
  1. Keep both enums.
  2. A roles/permissions table (RBAC with dynamic roles).
  3. **One enum `Role { STUDENT, FACULTY, ADMIN }` derived only from the email.**
- **Choice:** 3.
- **Why:** SRS S1 says the role is derived from the email, never from client input. One field = one truth. Dynamic RBAC (2) is overkill: fine-grained permissions belong to *club roles* in club-service, and "Placement Coordinator" belongs to placement-service — not global roles.
- The form still sends `accountType` (STUDENT/FACULTY), but it is used **only to choose which error message to show** ("this is not a student email"); the stored role always comes from the parser. ADMIN can never register — it is created by the seeder.

### D3 — University email rules: Strategy pattern in plain Java
- **Today:** regexes in YAML.
- **Options:**
  1. Regex in YAML (today) — can only say yes/no, cannot **extract** the batch and department; a typo in config silently opens a security hole (B1 is exactly that).
  2. `if/else` inside `RegistrationService` — mixes rules with orchestration (violates SRP), and every new format means editing the service (violates Open/Closed).
  3. **Strategy:** interface `UniversityEmailRule` with `StudentEmailRule` and `FacultyEmailRule`, used by `UniversityEmailPolicy`, which returns a value object `UniversityIdentity(role, departmentCode, batchCode)`.
- **Choice:** 3. Only the **domain** (`ddu.ac.in`) is configuration; the formats are code, with unit tests.
- **Why:** a new format (e.g. PhD scholars) = a new class, no edits to working code (OCP). Pure Java with no Spring → tested in milliseconds with a table of good and bad emails. The same policy is reused by login (F02) and by other services through a shared library later.
- **Rules:**
  - Student `24ceuog001@ddu.ac.in` → `^(\d{2})([a-z]{2,4})([a-z]{3})(\d{3})@domain$` → batch `24`, department `ce`. This is unambiguous: the identity part is always exactly 3 letters, so the regex engine gives the department the remaining 2–4 letters.
  - Faculty `mrudang.ce@ddu.ac.in` → `^([a-z]+)\.([a-z]{2,4})@domain$` → department `ce`, no batch.

### D4 — Departments and batches: natural `code` keys, checked at registration
- **Today:** `Department{name}` and `Batch{label}`, and the user stores `departmentId` / `batchId` (Mongo ObjectIds) that are never filled in.
- **Options for the key:** ObjectId reference · **business code** (`CE`, `24`).
- **Choice:** store `departmentCode` and `batchCode` on the user; `Department{code, name, active}`, `Batch{code, active}`.
- **Why:** the code is a **natural key** — it is inside the email, it goes into the JWT, and other services (club, event, placement) filter by it ("notify all CE 24 students"). An internal ObjectId would force every other service to call user-service to translate ids → that is **coupling**. Codes never change; names may.
- **Options for the list itself:** hard-coded (needs a redeploy) · trust the email (SRS requires an active check) · **database + seeder now, admin screens in F04**.
- **Caching:** not now. Registration is low traffic; a cache would add invalidation problems for no gain (**YAGNI**). If needed later: Spring Cache + Redis with a short TTL.

### D5 — Phone number: a value object
- **Options:** a `String` validated with `@Pattern` (today) · **`PhoneNumber` value object**.
- **Choice:** `PhoneNumber` that accepts `98765 43210`, `+91-9876543210`, … and always stores `+919876543210` (E.164).
- **Why:** one normalised form means the unique index really prevents duplicates (`9876543210` and `+91 98765 43210` would otherwise be two different strings). The rule lives in one class instead of being repeated in every DTO.

### D6 — Duplicates: pre-check **and** unique index
- **Why both:** the pre-check gives a fast, friendly answer. But between "check" and "insert", another request can insert the same email (**TOCTOU race**). Only the database's **unique index** is a real guarantee, so we also catch `DuplicateKeyException`. Rule: *validate in code for UX, enforce in the database for correctness.*

### D7 — Where unverified registrations live (the most important decision)
- **Today:** an unverified `User` is saved in MongoDB with the password chosen by whoever registered first.
- **Attack — account pre-hijacking:** an attacker registers `victim@ddu.ac.in` with *their own* password. The victim gets a code, thinks it is theirs, verifies → the account is active **with the attacker's password**. The same trick squats phone numbers and emails, and the users collection fills with junk accounts that need a cleanup job.
- **Options:**
  1. Keep unverified users in Mongo, return 409 for duplicates — vulnerable, and reveals which emails exist (SRS S10).
  2. Let a new registration overwrite an unverified one — still vulnerable: the attacker overwrites after the victim, and the victim verifies the attacker's data.
  3. Ask only for the email first, then the password after verification — secure, but changes the React UX (two separate screens).
  4. **Pending registration in Redis, bound to the browser that started it:**
     - `register` stores a `PendingRegistration` (name, password hash, phone, role, department, batch) under a random `registrationId`, with a 30-minute TTL, and puts that id in an **HttpOnly cookie** (`cc_reg`, `Path=/api/v1/auth`, `SameSite=Strict`).
     - The code is tied to that `registrationId`. `verify-email` needs the email + the code + the cookie.
     - The **User is created in MongoDB only after verification.**
- **Choice:** 4.
- **Why:**
  - **Pre-hijacking is impossible:** the attacker's attempt has its own id and its own code; the victim's browser holds only the victim's id, so the attacker's code doesn't verify the victim's attempt, and the attacker never sees the victim's code.
  - The users collection contains **only real accounts** → no cleanup job, and the phone and email unique indexes cannot be squatted.
  - **Zero frontend change:** the browser sends the cookie automatically, so the React app keeps calling `verifyEmail(email, code)`.
  - Redis TTL removes abandoned attempts for free.
- **No enumeration:** if the email already belongs to a real account, `register` returns **the same 202 and sets a cookie that verifies nothing**, and that person receives an email: "Someone tried to create an account with your email. If it was you, sign in or reset your password." (GitHub and Slack do the same.)
- **Trade-off:** you must enter the code in the same browser where you registered (opening the email on your phone is fine — you type the code on the laptop). Pending data lives only in Redis — if Redis restarts, the user simply registers again, which is acceptable for 30-minute temporary data.

### D8 — Verify without a distributed transaction: idempotency
- Verify touches **two stores** (Redis + MongoDB) and there is no transaction across them.
- **Options:**
  1. Delete the pending entry first, then insert the user → if the insert fails, the registration is lost (it would need a *compensation* step to put it back — a mini saga).
  2. **Check the code (Lua, atomic) → insert the user → delete the pending entry.**
- **Choice:** 2.
- **Why:** if two verify requests race, both pass the code check, but the **unique email index** lets exactly one insert win; the other gets `DuplicateKeyException` → "already verified, please sign in". If deleting the pending entry fails, it expires by TTL, and verifying again hits the same unique index. Every step is **safe to repeat (idempotent)**. This is a key microservices lesson: *with several data stores, design steps that can be retried instead of reaching for a distributed transaction.*
- The current `@Transactional` + `MongoTransactionManager` is not needed here: inserting one document is already atomic in MongoDB.

### D9 — One-time codes: a reusable component
- The same mechanics (generate, HMAC-hash, expire, count attempts, cool down, cap per hour) are needed again for **password reset (F03)**.
- **Choice:** a `OneTimeCodeService` with a `Purpose` (`REGISTRATION`, `PASSWORD_RESET`). Redis keys are namespaced by purpose, so the two flows never collide. It keeps your HMAC + Lua approach.
- **Fix B7:** the cooldown is a Redis token bucket with 1 token per 60 s (F02 D11). Taking a token is atomic, so exactly one of ten parallel requests wins. No check-then-set.
- **Email-bombing protection:** a per-inbox counter (max 5 codes/hour across *all* attempts), so nobody can flood a victim's inbox by registering many times. Per-IP limits come later in the gateway (SRS S8).
- **Settings:** code length 6, TTL **10 min** (SRS; today it is 5), max 5 wrong attempts, cooldown 60 s.

### D10 — Sending the email: a port with an adapter, sent asynchronously
- **Options:**
  1. Call `JavaMailSender` directly in the service (today) — business logic knows about SMTP; slow; failures break registration (B6).
  2. `@Async` on the existing service — faster, but the business code still depends on SMTP.
  3. Publish to a message broker → notification-service — the target architecture, but the broker doesn't exist yet.
  4. **Port and adapter (Hexagonal Architecture):** interface `VerificationCodeSender` (the *port*, owned by the business code) + `SmtpVerificationCodeSender` (the *adapter*), called asynchronously on a bounded thread pool.
- **Choice:** 4.
- **Why:** **Dependency Inversion** (the D in SOLID) — `RegistrationService` depends on an interface, not on SMTP. In the messaging phase we add `EventVerificationCodeSender` that publishes an event to the broker, and **not one line of `RegistrationService` changes**. Async keeps registration under the SRS 3-second target and isolates SMTP failures; the user can press "resend" after 60 s.
- **Bounded pool** (for example 4 threads, queue of 100) instead of unlimited threads: if SMTP hangs, we don't exhaust memory (**bulkhead** pattern).

### D11 — Response and error format: one envelope for the whole API
> Revised 2026-12-25: the frontend will be rewritten, so compatibility with the old React app is no longer a reason.

- **Options:**
  1. Bare DTOs + custom error.
  2. RFC 9457 `ProblemDetail` for errors (the HTTP standard, built into Spring), bare DTOs for success.
  3. **One envelope:** `{success, message, data}` and `{success, errorCode, message, details, path, timestamp}`.
- **Choice:** 3, on **every** endpoint. Only `204 No Content` has no body.
- **Why:** success and failure have one predictable shape, so a client needs one piece of code to read any answer. A typed `ErrorCode` enum (code + HTTP status + default message) replaces ad-hoc `IllegalArgumentException` (fixes B3, B4). The HTTP status stays correct as well: we never send `200` with `success: false`.
- **Trade-off:** `ProblemDetail` is understood by generic HTTP tools and ours is not. If we ever publish a public API, reconsider it; only `GlobalExceptionHandler` and `ApiErrorResponse` would change.
- **Security errors too:** Spring Security's filters run before controllers, where `@RestControllerAdvice` can't see them. `SecurityErrorHandler` passes them on, so a missing token is a JSON `401`, not an empty `403`.
- **DTO mapping:** entity → response DTO with **MapStruct** (`UserMapper`; an unmapped field fails the build). DTO → entity is *not* generated: `User.register(...)` enforces rules a field copier would skip (D14).
- **Where it lives:** inside user-service for now. When the **second** service needs it, we extract it to `common-lib` — never build a shared library before two real users exist (otherwise you guess the wrong abstraction).

### D12 — API paths and field names
- The service exposes `/api/v1/auth/register`, `/verify-email`, `/resend-verification`, with field `code`. The signed-in user's own account is `GET` / `PATCH /api/v1/users/me`.
- **Why `/v1`:** versioning lets us change the contract later without breaking old clients. The new frontend calls these paths directly through the gateway.

### D13 — Code structure: package-by-feature, a real package name
- **Options:** package-by-layer (`controller/`, `service/`, `repository/` — today) · **package-by-feature**.
- **Choice:** package-by-feature, base package `com.campusconnect.userservice` (instead of the placeholder `com.example`).
- **Why:** with package-by-layer, one feature is spread over 6 folders and everything is `public`. With package-by-feature, everything for registration sits together (**high cohesion**), unrelated features don't touch each other (**low coupling**), and helpers can be package-private. Renaming now is cheap; in 6 months it is expensive.
- Login/refresh code moves into `auth/` **without logic changes** (those come in F02).
- **Changed on 2026-12-26:** feature first, **then the same layer folders inside every feature** (`controller/`, `service/`, `repository/`, `model/`, `dto/`, `mapper/`, `config/`). **Why:** any path can be guessed, e.g. `auth/controller/AuthController`. **Trade-off:** classes used across those folders must be `public`. The layout and a "where do I look?" table are in `services/user-service/README.md`.

### D14 — Rich domain object instead of setters
- **Today:** `userMapper.toEntity(request)` followed by many `setXxx()` calls. Any code can create a user in an invalid state.
- **Choice:** a static factory `User.register(identity, name, passwordHash, phone)` that only creates users with every required field.
- **Why:** the object **protects its own invariants** (e.g. a student must have a batch; a faculty member has none). This is the difference between an *anemic* and a *rich* domain model.
- **Changed on 2026-12-26:** documents (`User`, `RefreshToken`, `Batch`, `Department`) are now **plain data** with getters and setters. All logic lives in the services: `RegistrationService.createUser`, `AdminAccountSeeder.newAdminAccount`, `UserService.applyProfileChanges`, `RefreshTokenService.firstTokenOfSession` / `nextTokenOfSession`. **Why:** one place to read the rules of a flow, and simpler classes to learn from. **Trade-off:** any code can now set fields, so services must set every required field themselves.

### D15 — Password hashing
- `DelegatingPasswordEncoder` (stores `{bcrypt}$2a$...`) instead of a bare `BCryptPasswordEncoder`.
- **Why:** the prefix records the algorithm, so if we ever move to Argon2, old hashes still work and are upgraded at the next login. Length 8–72 characters, because BCrypt ignores everything after 72 bytes — a longer password would give a false sense of security.

### D16 — Stateless service (added at approval: "services should be stateless for scaling")
- **Rule:** an instance keeps nothing in memory that the next request needs. Then we can run 1 or 10 instances behind a load balancer, kill or restart any of them, and no user notices (**horizontal scaling**).
- **Options for the in-between state of a sign-up:**
  1. HTTP session in instance memory: needs "sticky sessions" (each user pinned to one instance); a restart logs everyone out.
  2. Session replication between instances: complex, and every instance holds everyone's data.
  3. **External shared store (Redis) + a small id in a cookie or token (chosen).**
- **How F01 follows it:**

| State | Where it lives | Why that's stateless |
|---|---|---|
| Pending registration | Redis `reg:pending:*` | any instance can finish a sign-up another one started |
| Codes, attempts, cooldowns, hourly limits | Redis: Lua scripts for codes, Bucket4j for limits | the limits hold across all instances, not per instance |
| Who is signed in | JWT in each request; `SessionCreationPolicy.STATELESS` | no server-side session at all |
| Departments and batches | MongoDB, no in-memory cache | nothing to get out of sync between instances |
| Startup seeding | idempotent upserts + unique index | safe when 3 instances start at the same moment |

- **Known exception (accepted):** an email waiting in the in-memory mail queue is lost if its instance crashes. The user presses "resend". F09 (message broker + outbox) removes this.
- **Verified:** two instances (8081, 8082) were run against one Redis. Registering on one and resending or verifying on the other worked as one system.

---

## 5. LLD — low-level design

### Packages and classes
The tree below is the F01 plan. The current layout (feature → layer folders) is in `services/user-service/README.md`.
```
com.campusconnect.userservice
├── UserServiceApplication
├── common
│   ├── api        ApiResponse<T>, ApiErrorResponse    one envelope for the whole API (D11)
│   ├── error      ErrorCode (enum), BusinessException, GlobalExceptionHandler,
│   │              SecurityErrorHandler                401/403 from the security filters (D11)
│   └── config     AsyncConfig (bounded pool), PasswordConfig, SecurityConfig
├── university                                         "who belongs to the university"
│   ├── UniversityProperties                           domain = ddu.ac.in
│   ├── email      UniversityEmailRule (interface)     Strategy (D3)
│   │              StudentEmailRule, FacultyEmailRule
│   │              UniversityEmailPolicy               picks the rule, returns UniversityIdentity
│   │              UniversityIdentity (record)         role, departmentCode, batchCode
│   ├── Department, DepartmentRepository
│   ├── Batch, BatchRepository
│   └── DepartmentBatchSeeder                            idempotent upsert of depts, batches, admin
├── user
│   ├── User                                           MongoDB document: plain data (D14)
│   ├── Role (enum)                                    STUDENT, FACULTY, ADMIN (D2)
│   ├── PhoneNumber                                    value object (D5)
│   ├── UserController, UserService                    GET / PATCH /users/me
│   ├── UserMapper                                     entity → UserResponse (MapStruct)
│   └── UserRepository
├── verification                                       reusable for F03 (D9)
│   ├── OneTimeCodeService                             issue / verify / throttle
│   ├── Purpose (enum)                                 REGISTRATION, PASSWORD_RESET
│   ├── OneTimeCodeProperties
│   ├── VerificationCodeSender (port)                  D10
│   └── SmtpVerificationCodeSender (adapter, @Async)
├── registration
│   ├── RegistrationController                         HTTP only: validate, cookie, delegate
│   ├── RegistrationService                            orchestrates steps 1–10
│   ├── PendingRegistration (record)
│   ├── PendingRegistrationStore                       Redis adapter (D7)
│   ├── RegistrationCookie                             builds/reads the cc_reg cookie
│   └── dto        RegisterRequest, VerifyEmailRequest, ResendVerificationRequest, RegistrationAccepted
└── auth                                               login / refresh / logout; logic unchanged until F02
    ├── AuthController, AuthService, CustomUserDetailsService
    ├── jwt            JwtService, JwtProperties, JwtAuthenticationFilter
    ├── refreshtoken   RefreshToken, its repository and service
    └── dto            LoginRequest, RefreshTokenRequest, LogoutRequest, AuthResponse
```

### Design principles visible in this design
- **SRP:** the controller does HTTP, the service orchestrates, rules sit in the policy, storage in the store.
- **OCP:** new email format = new Strategy class.
- **DIP:** the service depends on the `VerificationCodeSender` port, not on SMTP.
- **Value objects:** `PhoneNumber`, `UniversityIdentity`.
- **Patterns:** Strategy, Ports & Adapters, Repository, Static Factory, DTO.
- **Idempotency** and **atomic operations** instead of distributed transactions.

### MongoDB — `users` collection (only verified accounts)
| Field | Type | Notes |
|---|---|---|
| `_id` | ObjectId | |
| `name` | string | 2–80 characters |
| `email` | string | lower-case, **unique index** |
| `password_hash` | string | `{bcrypt}…` |
| `role` | string | STUDENT / FACULTY / ADMIN |
| `department_code` | string | e.g. `CE` |
| `batch_code` | string | e.g. `24`; null for faculty |
| `phone` | string | `+91…`, **unique index** |
| `avatar_url`, `active`, `email_verified_at`, `created_at`, `updated_at` | | |

Index `{department_code, batch_code}` is added now because the next services will ask "all students of CE batch 24".

### Redis keys
| Key | Type | TTL | Purpose |
|---|---|---|---|
| `reg:pending:{registrationId}` | hash | 30 min | the pending registration (D7) |
| `otp:{purpose}:{subjectId}` | hash `{hash, attempts}` | 10 min | the code; subjectId = registrationId for REGISTRATION |
| `otp:cooldown:{purpose}:{subjectId}` | Bucket4j bucket | ~60 s | 1 code per 60 s (D9, F02 D11) |
| `otp:sent:{sha256(email)}` | Bucket4j bucket | ~1 h | max 5 codes per inbox per hour |

Emails are hashed in key names so the raw addresses never appear in Redis keys or Redis logs.

---

## 6. API contract

### `POST /api/v1/auth/register` → `202 Accepted`
```json
{ "name": "Asha Patel", "email": "24ceuog001@ddu.ac.in", "phone": "98765 43210",
  "password": "********", "accountType": "STUDENT" }
```
```json
{ "success": true,
  "message": "Check your university email for a 6-digit verification code.",
  "data": { "email": "24ceuog001@ddu.ac.in", "codeExpiresInSeconds": 600, "resendAvailableInSeconds": 60 } }
```
Header: `Set-Cookie: cc_reg=<id>; HttpOnly; Path=/api/v1/auth; SameSite=Strict; Max-Age=1800` (`Secure` in production).
Why **202** and not 201: nothing has been *created* yet — the request was accepted and the account will exist after verification.

### `POST /api/v1/auth/verify-email` → `200 OK`
```json
{ "email": "24ceuog001@ddu.ac.in", "code": "482913" }
```
```json
{ "success": true, "message": "Email verified. You can now sign in.",
  "data": { "id": "…", "name": "Asha Patel", "email": "…", "role": "STUDENT",
            "departmentCode": "CE", "batchCode": "24", "phone": "+919876543210", … } }
```
`data` is the same `UserResponse` that login and `GET /users/me` return: one DTO for one concept.

### `POST /api/v1/auth/resend-verification` → `202 Accepted`
`{ "email": "…" }` + cookie → same generic message as register.

### Every error looks like this
```json
{ "success": false, "errorCode": "VALIDATION_FAILED", "message": "Some fields are invalid.",
  "details": { "phone": "Enter a valid 10-digit Indian mobile number" },
  "path": "/api/v1/auth/register", "timestamp": "2026-12-25T08:30:00Z" }
```
`details` is left out when there is nothing to add. Tested in `api/ApiContractTest`.

### Error codes
| errorCode | HTTP | When |
|---|---|---|
| `VALIDATION_FAILED` | 400 | missing / invalid fields; `details` lists each field |
| `EMAIL_NOT_STUDENT_FORMAT` / `EMAIL_NOT_FACULTY_FORMAT` | 400 | the email doesn't match the chosen account type |
| `DEPARTMENT_NOT_ACTIVE` / `BATCH_NOT_ACTIVE` | 400 | reference data check (D4) |
| `PHONE_ALREADY_IN_USE` | 409 | mobile number belongs to another account |
| `VERIFICATION_FAILED` | 400 | wrong / expired code or missing cookie; `details.attemptsLeft` |
| `RESEND_TOO_SOON` | 429 | within 60 s; `Retry-After` header |
| `CODE_LIMIT_REACHED` | 429 | 5 codes in the last hour for this inbox |
| `ACCOUNT_ALREADY_EXISTS` | 409 | only in the verify race (D8) |
| `MALFORMED_REQUEST` | 400 | the body is not valid JSON, or a value has the wrong type |
| `UNAUTHENTICATED` / `INVALID_CREDENTIALS` / `INVALID_REFRESH_TOKEN` | 401 | no valid token / wrong login / session ended |
| `ACCESS_DENIED` | 403 | signed in, but the role doesn't allow it |
| `NOT_FOUND` / `METHOD_NOT_ALLOWED` / `UNSUPPORTED_MEDIA_TYPE` | 404 / 405 / 415 | no such endpoint, method or body format |
| `INTERNAL_ERROR` | 500 | anything unexpected; details only in logs |

Note on `PHONE_ALREADY_IN_USE`: it reveals that *some* account uses that number. We accept that (phone numbers are far less sensitive than emails, and the user needs to know why they can't register). Flag it if you disagree.

---

## 7. Tests
- **Unit (no Spring, fast):** `UniversityEmailPolicy` with a table of ~20 good and bad emails; `PhoneNumber`; `RegistrationService.createUser` sets every required field; `RegistrationService` with mocked ports.
- **Integration (Testcontainers — real MongoDB and Redis in Docker):** full register → verify → login-ready flow through HTTP; wrong code ×5 → locked; resend cooldown; the attacker's code doesn't verify the victim's attempt (D7); two parallel verifies create exactly one user (D8); a duplicate phone.
- **Why Testcontainers instead of an embedded/in-memory database:** tests then run against the same MongoDB and Redis versions as production, including unique indexes and Lua scripts that embedded fakes don't support correctly.
- Needs **Docker Desktop running** (it is installed, but the daemon was not running when I checked).

---

## 8. Changes to other documents
- SRS R1.3 says "signed in" after verification; the real app sends users to the login page. The SRS will be corrected to "account verified; user signs in".
- SRS R1.1 output becomes "202 accepted, code emailed" (no account until verification).

## 9. Your turn (you write these; I review them like a pull request)

**Task A — `PhoneNumber` value object** (package `user`)
- `PhoneNumber.of(String raw)` accepts `9876543210`, `98765 43210`, `+91 98765-43210`, `09876543210`; returns a `PhoneNumber` whose `value()` is `+919876543210`.
- Rejects: fewer or more than 10 digits after removing the prefix, a first digit outside 6–9, letters.
- Immutable (a Java `record` is a good fit — why?).
- Write the unit tests first (JUnit 5 `@ParameterizedTest` with `@CsvSource`), then the class.
- *Hint:* strip everything except digits and `+`, then handle the `+91` / `91` / `0` prefixes.

**Task B — the test table for `StudentEmailRule`**
- Write at least 10 rows of `email → expected (batch, department)` or "rejected", including tricky ones: a 2-letter and a 4-letter department, upper-case input, extra spaces, the wrong domain, a faculty-style address.
- I implement the rule; your table decides whether it's correct.

## 10. Break it (tests that fail first, then pass)
1. **Race:** fire 2 parallel `verify-email` requests with the right code → assert exactly one user exists (D8).
2. **Hijack:** an attacker's registration of the same email from another "browser" (cookie) → the attacker's code must not verify the victim's attempt, and vice versa (D7).
3. **Cooldown race:** 10 parallel `resend-verification` requests → exactly one code is sent (D9, bug B7).
4. **Privilege escalation:** register `24ceuog001@ddu.ac.in` with `accountType: FACULTY` → rejected, and nothing stored (bug B1).

## 11. Implementation notes: what changed from the design, and why

| Design said | Implemented | Why |
|---|---|---|
| Cookie `SameSite=Strict`, `Path=/api/v1/auth` | `SameSite` and `Secure` configurable (`Lax` locally, `None; Secure` in production), `Path=/api` | The live frontend (Vercel) and API (Railway) are different sites, so a Strict or Lax cookie would never be sent; the Node app uses `None` for the same reason. `/api` also covers the `/api/auth` path the gateway will expose. |
| One port `VerificationCodeSender` | Two ports: `verification.VerificationCodeSender` + `registration.ExistingAccountNotifier`, one adapter `mail.SmtpMailer` | Each port is owned by the package that needs it, so the dependencies point inward (adapter to business code) and there is no package cycle. |
| Error `INVALID_PHONE_NUMBER` | `@ValidPhoneNumber` constraint gives `VALIDATION_FAILED` with `details.phone` | The form shows phone errors next to the field, like every other field error; the rule is still defined once, in `PhoneNumber`. |
| D8: two parallel verifies both pass the code check | The Lua script deletes the code on first success, so only one passes; the unique index is a second layer | Defence in depth. Checked by deleting both protections: the race test then created 8 accounts. |
| Seeder also creates the admin | Departments and batches only | Admin login is first needed in F04; seeding it needs an initial-password secret, which F04 will design. |
| Redis key `otp:{purpose}:{subject}` | `otp:code:…`, `otp:cooldown:…`, `otp:sent:<sha256(email)>` | One readable prefix per kind of key. |

**Problems found while implementing (all fixed):**
1. `spring.data.mongodb.auto-index-creation` was off, so the `@Indexed(unique = true)` annotations never created any index. Duplicate emails were possible under concurrency. A test now checks the indexes exist.
2. `JwtAuthenticationFilter` was both a `@Component` and a `@Bean`, and Spring Boot also registered it as a plain servlet filter. It is now created only inside the security chain.
3. Passwords stored before F01 have no `{bcrypt}` prefix. Without a fallback, every existing user would have been unable to sign in (`PasswordConfig`).
4. The SMTP health check made the whole service report DOWN when mail failed (`management.health.mail.enabled: false`).
5. **Don't point the config server's git backend at your working copy.** During testing it hard-reset `CampusConnect_config` to `origin/main` and dropped a local commit (recovered from the reflog). Local development now uses the config server's `native` profile, which only reads files.
6. MongoDB transactions need a replica set: the test MongoDB now runs as one, like Atlas.

**Run it locally** (no Atlas, no Gmail needed):
```
cd services/user-service
cp .env.example .env              # then fill in REDIS_PASSWORD, JWT_PRIVATE_KEY, OTP_HMAC_SECRET
docker compose up -d              # MongoDB (replica set, port 27018), Redis, Mailpit
# config server, in a second terminal:
cd infrastructure/config-server && SPRING_PROFILES_ACTIVE=native mvn spring-boot:run
# user-service, in a third terminal (or Run in IntelliJ, working directory = services/user-service):
mvn spring-boot:run               # http://localhost:8081
```
Emails don't leave your PC: open **http://localhost:8025** (Mailpit) to read the verification code.
`mvn test` needs only Docker; it starts its own MongoDB and Redis.

## 12. Review checklist for you
- [ ] D2 — the role comes only from the email; `GlobalRole` and `AccountType` storage are removed.
- [ ] D7 — pending registration in Redis + cookie (the biggest change from the current code).
- [ ] D11 — one envelope on every endpoint instead of `ProblemDetail`.
- [ ] D13 — rename the package to `com.campusconnect.userservice` and restructure by feature.
- [ ] Anything that isn't clear enough to explain to someone else.
