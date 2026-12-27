# user-service walkthrough: Postman + breakpoints

Follow one request at a time from Postman into the code. Every step lists the breakpoints in the order the request hits them.
Paths are under `services/user-service/src/main/java/com/campusconnect/userservice/`. Line numbers are from 2026-12-26; if code moved, open the class and press **Ctrl+F12** to find the method.

## 1. Start everything

| What | How | Check |
|---|---|---|
| MongoDB, Redis, Mailpit | `cd services/user-service` then `docker compose up -d` | `docker ps` shows 3 healthy containers |
| Config server | IntelliJ: run `ConfigServerApplication` with profile `native` (Run configuration → *Active profiles* `native`, or *Program arguments* `--spring.profiles.active=native`). It reads `D:/CampusConnect/CampusConnect_config` | http://localhost:8889/user-service/default |
| discovery-server (Eureka) | IntelliJ: run `discovery-server` (first time: right-click `infrastructure/discovery-server/pom.xml` → *Add as Maven Project*). Reads `infrastructure/discovery-server/.env` | http://localhost:8761, sign in with `EUREKA_USERNAME` / `EUREKA_PASSWORD` from that `.env` |
| user-service | IntelliJ: **Debug** `UserServiceApplication` (Shift+F9). Working directory must be `services/user-service`, so `.env` is found | http://localhost:8081/actuator/health → `UP`; after about 30 s the Eureka dashboard lists `USER-SERVICE` as `UP` |
| Mailpit inbox | http://localhost:8025 | every email the service sends lands here |

On its first start the service creates `admin@ddu.ac.in`; its password is `ADMIN_INITIAL_PASSWORD` in `services/user-service/.env`.

## 2. Postman

1. **Import** `services/user-service/postman/user-service.local.postman_collection.json`. It already holds the admin password and is git-ignored, like `.env`. The committed `user-service.postman_collection.json` is the same collection with `adminPassword` empty.
2. Run the folders **in order**, one request at a time, or all at once with **Run collection** (45 requests, 47 checks). Scripts save `accessToken`, `code`, `userId` and `resetToken` for you.
3. Every send of **1.1 Register** makes a new student email (like `24cekqz482@ddu.ac.in`: batch 24, department CE) and phone, so the collection can be run again and again.
4. Cookies are sent by hand, so the collection doesn't depend on Postman's cookie jar. **1.1 Register** saves the `cc_reg` value in `{{registrationCookie}}`; 1.2 and 1.4 send it in a `Cookie` header (Headers tab), with the cookie jar turned off for those requests (Settings tab). Logins save `cc_refresh` in `{{refreshCookie}}` for refresh and logout. A browser does all this by itself.

## 3. How every request travels

```
Postman
  → Tomcat (port 8081)
  → Spring Security filter chain
       ├─ public URL?   → token ignored             SecurityConfig.java:70
       └─ else: Bearer token → check signature, exp, iss, aud (Spring's JwtDecoder)
                 fail → 401                         SecurityErrorHandler.java:27
                 wrong role → 403                   SecurityErrorHandler.java:34
  → Controller   (HTTP only: read body, validate @Valid, set cookies)
  → Service      (business rules)
  → Repository / Store → MongoDB or Redis
  ← DTO wrapped in ApiResponse {success, message, data}
  ← any BusinessException → GlobalExceptionHandler.java:30 → {success:false, errorCode, ...}
```

**Keep these 4 breakpoints on all the time** (`common/`):

| Breakpoint | Stops when |
|---|---|
| `config/SecurityConfig.java:70` | every request: is this URL public? |
| `error/GlobalExceptionHandler.java:30` | a business error (wrong code, limit reached…) |
| `error/GlobalExceptionHandler.java:42` | validation failed (bad email, short password…) |
| `error/SecurityErrorHandler.java:27` and `:34` | 401 (no or bad token) and 403 (wrong role) |

**Debugger keys:** F8 next line · F7 into a method · Shift+F7 choose which call to step into · Shift+F8 out · F9 run to the next breakpoint · Alt+F8 evaluate an expression.

**Inside Spring (optional):** Ctrl+N, tick *Include non-project items*, open `JwtAuthenticationProvider` and break in `authenticate`: you see the token being decoded and turned into roles.

## 4. Step by step

### 0. Start here
| Request | Expect | Breakpoints | Watch / learn |
|---|---|---|---|
| Health | 200 `UP` | none (Spring Actuator) | the service is alive |
| Public key (JWKS) | 200 `{keys:[{kid, n, e}]}` | `auth/controller/JwksController.java:22` → `auth/config/TokenSigningKey.java:47` | only the **public** half is published; `Cache-Control: max-age=300` header |

### 1. Registration
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 1.1 Register | 202 + `cc_reg` cookie | `registration/controller/RegistrationController.java:33` → `registration/service/RegistrationService.java:51` → `:110` (identifyByEmail) → `university/service/UniversityEmailPolicy.java:20` → `university/service/DepartmentBatchChecker.java:19` → `registration/repository/PendingRegistrationStore.java:21` → `verification/service/OneTimeCodeService.java:55` → `:63` → `common/ratelimit/RateLimiter.java:21` → `common/mail/SmtpMailer.java:32` → `registration/controller/RegistrationCookie.java:20` | the email decides role, department and batch (`24ceuog001` → STUDENT, CE, 24) · **nothing is in MongoDB yet**, only Redis `reg:pending:<id>` · the code is stored as an HMAC hash · `SmtpMailer` runs on a `mail-` thread (look at the Threads tab): the response doesn't wait for SMTP |
| 1.2 Resend at once | 429 `RESEND_TOO_SOON` + `Retry-After` | `RegistrationController.java:53` → `RegistrationService.java:92` → `OneTimeCodeService.java:63` → `RateLimiter.java:21` (probe not consumed) → `GlobalExceptionHandler.java:30` | token bucket: 1 code per 60 s |
| Read the newest code from Mailpit | 200, saves `{{code}}` | none (Mailpit) | waits 1 s for the email, then checks it is for `{{studentEmail}}` · or open http://localhost:8025 |
| 1.4 Verify email | 200, the new user | `RegistrationController.java:43` → `RegistrationService.java:75` → `PendingRegistrationStore.java:26` → `OneTimeCodeService.java:78` → `RegistrationService.java:139` (createUser) | the browser's `cc_reg` cookie finds the pending registration · `verify-code.lua` compares and deletes the code in one step · only now the user is inserted into MongoDB |
| 1.5 Register the same email again | 202, the same answer as 1.1 | `RegistrationService.java:57` → `common/mail/SmtpMailer.java:48` | nobody can find out which emails have accounts: the owner gets a "you already have an account" email instead of a code |

Try also: verify with a wrong code → 400 `VERIFICATION_FAILED` with `attemptsLeft`; after 5 wrong codes the code is deleted.

### 2. Login and session
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 2.1 Login | 200 `accessToken` + `cc_refresh` cookie | `auth/controller/AuthController.java:30` → `auth/service/AuthService.java:38` → `auth/service/LoginAttemptLimiter.java:22` → `RateLimiter.java:21` → `auth/service/RefreshTokenService.java:36` → `:85` (firstTokenOfSession) → `AuthService.java:93` → `auth/service/AccessTokenIssuer.java:32` → `auth/controller/RefreshCookie.java:21` → `AuthController.java:52` | the attempt is counted **before** the password check · a new `session_id` (later the `sid` claim) · paste the token at https://jwt.io to read its claims · the refresh token is random and only its SHA-256 hash is stored |
| 2.2 Wrong password | 401 `INVALID_CREDENTIALS` | `AuthService.java:38` → `GlobalExceptionHandler.java:30` | same answer as an unknown email; after 5 tries → 429 |
| 2.3 Refresh | 200, new `accessToken` + new cookie | `AuthController.java:36` → `AuthService.java:60` → `RefreshTokenService.java:42` (rotate) → `:73` (findCurrentToken) → `AccessTokenIssuer.java:32` | no body: the **cookie** is the credential · the old refresh token is marked used, a new one is issued in the same session (rotation) |

### 3. My profile and people
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 3.1 My profile | 200 | `SecurityConfig.java:70` → `user/controller/UserController.java:24` → `user/service/UserService.java:24` → `user/service/CurrentUserService.java:29` | in `CurrentUserService`, evaluate `SecurityContextHolder.getContext().getAuthentication()`: the user id from `sub` and the role `ROLE_STUDENT` |
| 3.2 Update my profile | 200, `theme: DARK` | `UserController.java:29` → `UserService.java:28` → `:40` (applyProfileChanges) | only the 4 profile fields are written (`$set`), so an admin's change to `is_active` at the same moment is never overwritten |
| 3.3 Search people | 200, a page | `user/controller/PeopleController.java:25` → `user/service/PeopleService.java:32` → `user/repository/UserSearchRepositoryImpl.java:25` | public fields only (id, name, role, department, batch, photo): no email or phone |
| 3.4 One profile | 200 | `PeopleController.java:36` | |
| 3.5 No token | 401 `UNAUTHENTICATED` | `SecurityErrorHandler.java:27` | the request never reaches a controller |
| 3.6 Find by full email | 200, one person | `PeopleService.java:32` → `UserSearchRepositoryImpl.java:25` | the email must match exactly; the answer still has no email (F05b D3) |
| 3.7 Picker: students of CE or IT | 200 | as 3.6 | `department=CE,IT` and `department=CE&department=IT` mean the same; in `search`, watch one condition added per filter (F05b D2) |
| 3.8 Picker with role ADMIN | 400 `INVALID_PARAMETER` | `PeopleService.java:32` | the admin can never be picked |

### 4. Departments and batches
| Request | Expect | Breakpoints | Watch / learn |
|---|---|---|---|
| 4.1 Departments | 200, 7 departments | `university/controller/DepartmentController.java:29` | created at startup by `DepartmentBatchSeeder` |
| 4.2 Batches | 200, the last 6 years | `university/controller/BatchController.java:29` | |

### 5. Password
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 5.1 Change password | 200, a new `accessToken` | `password/controller/PasswordController.java:49` → `password/service/PasswordService.java:89` → `LoginAttemptLimiter.java:22` → `RefreshTokenService.java:68` (endAllSessions) | wrong current passwords count like login attempts · every other device is signed out; this one gets a new session |
| 5.2 Send a reset code | 202 | `PasswordController.java:31` → `PasswordService.java:49` → `OneTimeCodeService.java:55` | an unknown email gets the same 202: nobody can test which emails exist |
| Read the newest code | 200 | none | |
| 5.4 Check the code | 200 `resetToken` (15 min) | `PasswordController.java:38` → `PasswordService.java:60` → `password/repository/ResetSessionStore.java:20` | the code becomes a one-time reset token |
| 5.5 Set the new password | 200 | `PasswordController.java:43` → `PasswordService.java:73` → `ResetSessionStore.java:26` → `RefreshTokenService.java:68` | `GETDEL`: the reset token works once · every session ends |
| 5.6 Old session | 401 `INVALID_REFRESH_TOKEN` | `RefreshTokenService.java:73` | |
| 5.7 Login | 200 | as 2.1 | |

### 6. Admin
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 6.1 Admin login | 200, role ADMIN | as 2.1 | |
| 6.2 Student → admin URL | 403 `ACCESS_DENIED` | `SecurityErrorHandler.java:34` | `/api/v1/admin/**` needs `ROLE_ADMIN` |
| 6.3 Search accounts | 200 | `admin/controller/UserAccountController.java:29` → `admin/service/UserAccountService.java:36` → `user/repository/UserSearchRepositoryImpl.java:25` | filters: `role`, `department`, `active` |
| 6.4 Deactivate | 200 `active:false` | `UserAccountController.java:41` → `UserAccountService.java:53` → `RefreshTokenService.java:68` → `:142` (endSessions) → `auth/repository/EndedSessionStore.java:23` → `audit/service/AuditLog.java:36` | refresh tokens revoked · `auth:ended-session:<sid>` written for the gateway · an audit entry |
| 6.5 Student is refused | 403 `ACCOUNT_DISABLED` | `CurrentUserService.java:29` | the token is still valid, but the account check refuses it |
| 6.6 Activate | 200 | as 6.4 | |
| 6.7 Audit log | 200: `ACCOUNT_ACTIVATED`, `ACCOUNT_DEACTIVATED`, `PASSWORD_RESET`, `PASSWORD_CHANGED` | `audit/controller/AuditController.java:25` | who did what, when |
| 6.8 Create a department | 201 (409 on the second run) | `DepartmentController.java:39` → `university/service/DepartmentService.java:41` | the unique index decides duplicates |
| 6.9 All departments | 200, includes inactive | | |
| 6.10 Faculty list | 200, faculty only | as 6.3 | the faculty list of R2.4 is the account list with `role=FACULTY` (F05b D1) |
| 6.11 User statistics | 200 | `admin/controller/UserStatsController.java:19` → `admin/service/UserStatsService.java:22` | 4 count queries on every request, nothing stored (F05b D4) |

### 7. Profile photo
| Request | Expect | Breakpoints | Watch / learn |
|---|---|---|---|
| 7.1 Upload ticket | 503 `MEDIA_NOT_CONFIGURED`, or 200 when Cloudinary keys are in `.env` | `media/controller/AvatarController.java:26` → `media/service/AvatarService.java:37` | the browser uploads straight to Cloudinary with a signed ticket; the file never passes through our service |

### 8. Sign out
| Request | Expect | Breakpoints, in order | Watch / learn |
|---|---|---|---|
| 8.1 Login | 200 | | |
| 8.2 Logout | 204, cookie cleared | `AuthController.java:41` → `RefreshTokenService.java:61` → `:142` → `EndedSessionStore.java:23` | ends **this** session only |
| 8.3 Refresh | 401 | | |
| 8.4 Login again | 200 | | |
| 8.5 Logout everywhere | 204 | `AuthController.java:47` → `RefreshTokenService.java:68` | ends **every** session of the user |
| 8.6 Refresh | 401 | | |

The access token from 8.4 still works on user-service for up to 15 minutes: the gateway (F07) will refuse it at once using `auth:ended-session:<sid>`.

## 5. Look at the data

**Redis:**
```
docker exec -it campusconnect-redis sh -c 'redis-cli -a "$REDIS_PASSWORD" --no-auth-warning'
KEYS *                      reg:pending:…, otp:code:…, otp:cooldown:…, login:attempts:…, auth:ended-session:…
HGETALL reg:pending:<id>    a pending registration
TTL <key>                   seconds until Redis deletes it
```
Rate-limit keys (`otp:cooldown`, `otp:sent`, `login:attempts`) hold binary Bucket4j state.

**MongoDB:** MongoDB Compass → `mongodb://localhost:27018/?directConnection=true` → database `campusconnect_users` → `users`, `refresh_tokens`, `audit_events`, `departments`, `batches`.

## 6. If something gets in the way

| Problem | Fix |
|---|---|
| 429 everywhere after testing | wait for `Retry-After`, or in redis-cli: `DEL login:attempts:<hash>` / `FLUSHDB` (wipes all Redis data) |
| Code expired | codes live 10 min: send a new one (1.2 after 60 s) |
| 1.4 says "We could not find your registration" | the `cc_reg` cookie is missing or belongs to another registration: run 1.1 again, then 1.2 → Mailpit → 1.4 without re-sending 1.1 in between |
| 401 on a protected request | the access token lives 15 min: run 2.3 Refresh |
| 6.1 Admin login fails | you changed the admin password: put the new one in the collection variable `adminPassword` |
| Startup fails: config server | start `ConfigServerApplication` with profile `native` first |
