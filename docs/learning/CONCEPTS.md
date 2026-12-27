# Concepts log

Every concept we use, in plain words, with **where it lives in our code** and a typical interview question.
Concepts are added when a feature is closed; F01 entries are filled in from its design and will be linked to code after implementation.

| Concept | In one line | Where in CampusConnect | Interview question |
|---|---|---|---|
| ADR (Architecture Decision Record) | Write down a decision with its options and reasons, next to the code. | `docs/features/*` | "How do you document architecture decisions?" |
| 12-Factor config | Secrets come from the environment, never from git. | F01 Step 0 | "How do you manage secrets in microservices?" |
| Strategy pattern | Interchangeable rule classes behind one interface. | F01 D3 — `UniversityEmailRule` | "Give a real example of the Strategy pattern." |
| Open/Closed principle | Add behaviour with new classes instead of editing working ones. | F01 D3 | "What does OCP mean in practice?" |
| Natural key vs surrogate key | A business code (`CE`) vs an internal id (ObjectId). | F01 D4 — `departmentCode` | "When would you store a code instead of a foreign id?" |
| Value object | A small immutable type that validates and normalises itself. | F01 D5 — `PhoneNumber` | "Entity vs value object?" |
| TOCTOU race | Checking then acting lets another request slip in between. | F01 D6, D9 (bug B7) | "Why isn't 'check if exists, then insert' enough?" |
| Unique index as the real guarantee | The database, not application code, enforces uniqueness. | F01 D6, D8 | "How do you prevent duplicates under concurrency?" |
| Account pre-hijacking | Attacker registers your email first with their password. | F01 D7 | "How would you design a secure sign-up flow?" |
| Account enumeration | Responses that reveal which emails have accounts. | F01 D7 | "Why should 'forgot password' say the same thing for every email?" |
| Idempotency | An operation that is safe to repeat. | F01 D8 — verify | "How do you stay consistent across two data stores without a distributed transaction?" |
| Atomic Redis operations | Lua scripts and Bucket4j's compare-and-swap: check-and-act in one step. | F01 D9, F02 D11 | "How do you implement a rate limit or cooldown safely?" |
| Ports & Adapters (Hexagonal) | Business code owns an interface; infrastructure implements it. | F01 D10 — `VerificationCodeSender` | "What is hexagonal architecture and why use it?" |
| Dependency Inversion | Depend on abstractions, not concrete infrastructure. | F01 D10 | "Explain the D in SOLID with an example." |
| Bulkhead | Bounded thread pool so one slow dependency can't exhaust the service. | F01 D10 — `AsyncConfig` | "What is the bulkhead pattern?" |
| Strangler Fig migration | Replace a legacy system piece by piece behind a router. | F01 D11, D12 | "How would you migrate a monolith to microservices?" |
| API versioning | `/api/v1/...` so the contract can evolve. | F01 D12 | "How do you version REST APIs?" |
| Package-by-feature | Group code by business capability, not by layer. | F01 D13 | "How do you structure a Spring Boot service?" |
| Rich vs anemic domain model | Objects that protect their own invariants vs bags of setters. | F01 D14 — we chose plain documents + logic in services | "What is an anemic domain model?" |
| Testcontainers | Integration tests against real databases in Docker. | F01 tests | "How do you test code that uses MongoDB/Redis?" |
| Stateless service | No request depends on memory of a previous one; shared state lives in Redis or the database. | F01 D16 | "What makes a service horizontally scalable?" |
| Defence in depth | Two independent protections, so one bug isn't enough to break the guarantee. | F01 §11: Lua single-use code + unique index | "Why have a unique index if the code already checks?" |
| Fake adapter | A test implementation of a port that records instead of acting. | `support/RecordingMailer` | "Mock vs fake vs stub?" |
| Testing the test | Break the code on purpose; a good test must turn red. | F01 §11: race test went to 8 accounts | "How do you know your tests actually test something?" |
| Fail-fast configuration | Validate settings at startup so a missing secret stops the service immediately. | `@Validated` properties records | "Where should configuration errors surface?" |
| Health check scope | Health should reflect "can I serve requests", not every optional dependency. | `management.health.mail.enabled: false` | "What belongs in a readiness probe?" |
| Idempotent startup work | Seeding that is safe to run repeatedly and concurrently. | `DepartmentBatchSeeder` (upsert + setOnInsert) | "How do you seed data with several instances?" |
| Asymmetric signing (RS256) | Private key signs, public key checks: checkers can't forge. | F02 D3 — `SigningKeys`, `AccessTokenIssuer` | "Why RS256 over HS256 in microservices?" |
| JWKS + `kid` | Public keys published as JSON; the token names its key, so a checker knows when to fetch a new one. | `/.well-known/jwks.json`, `JwksController` | "How do you rotate JWT signing keys without logging users out?" |
| Resource server | Each service checks tokens itself, with no call to the issuer per request. | `SecurityConfig.oauth2ResourceServer` | "How does service B trust a token issued by service A?" |
| Refresh token rotation + reuse detection | Every refresh swaps the token; a used token coming back ends the session. | F02 D7 — `RefreshTokenService.rotate` | "How do you detect a stolen refresh token?" |
| Optimistic, ordered writes instead of a transaction | Single-document atomic updates in a crash-safe order. | F02 D6 — insert next, then conditional `used_at` | "When don't you need a database transaction?" |
| TTL index | MongoDB deletes documents after a date field passes. | `RefreshToken.expiresAt` | "How do you expire data automatically in MongoDB?" |
| HttpOnly cookie vs localStorage | JavaScript can't read an HttpOnly cookie, so XSS can't steal it. | F02 D9 — `cc_refresh` | "Where should a SPA keep its tokens?" |
| Token bucket rate limiting | A bucket holds N tokens; each request takes one; tokens come back over time. Stored in Redis so all instances share it. | F02 D11 — `RateLimiter` (Bucket4j) | "How would you rate-limit an API across several instances?" |
| Brute-force limit, count before check | Count the attempt atomically before checking, so parallel guesses can't race past. | `LoginAttemptLimiter` → `RateLimiter` | "How do you rate-limit login across several instances?" |
| User enumeration / timing | Same answer and same work for unknown and known accounts. | `AuthService.login` (dummy BCrypt hash) | "How can a login form leak which emails exist?" |
| Reset session (code → short token) | A correct code is swapped for a one-use token that allows one action for 15 minutes. | F03 D2 — `ResetSessionStore` | "How do you design a secure forgot-password flow?" |
| Atomic single use (GETDEL) | Read and delete in one step, so only one parallel request wins. | F03 D3 — `ResetSessionStore.consume` | "How do you make a token single-use across many instances?" |
| Audit log | Insert-only who/what/when/target/from/to records of important changes. | F03 D5 — `audit/AuditLog` | "What belongs in an audit log, and why insert-only?" |
| Bootstrapped admin | The first privileged account comes from configuration at startup, created only if missing. | F04 D1 — `AdminAccountSeeder` | "How do you create the first admin in a system with no admin sign-up?" |
| Revoking stateless tokens | A JWT can't be deleted; carry a session id (`sid`); user-service writes a short-lived list of ended sessions in Redis, the gateway reads it. | F02 D10 — `EndedSessionStore` | "How do you sign a user out at once when you use JWTs?" |
| Regex injection | User text inside a regex must be quoted, or `.*` matches everything and crafted patterns can be slow. | F04 D4 — `Pattern.quote` | "How do you build a safe search on MongoDB?" |
| Lost update | Two writers read, change, write the whole document: the second write undoes the first. Fix: update only your fields. | F05 D1 — `UserRepository.saveProfile` | "Two requests edit one record at once. What can go wrong?" |
| Signed direct upload | The server signs exactly what may be uploaded; the browser sends the file straight to storage. | F05 D3 — `AvatarService.createUploadTicket` | "How do you handle file uploads without them passing through your service?" |
| Response signature | The storage signs its answer, so the server can trust what the browser relays. | F05 D3 — `CloudinarySigner.isGenuineUpload` | "How do you trust data that came back through the client?" |
| Public DTO | A separate response type per audience, so a new field can never leak by accident. | F05 D4 — `PublicProfileResponse` | "How do you stop an API from leaking private fields?" |
| Repository fragment | Your own query code added to a Spring Data repository: an interface plus a class named `…Impl`. | F05b D2 — `UserSearchRepositoryImpl` | "How do you write a query with optional filters in Spring Data?" |
| API composition | One screen shows data owned by several services; the client (or a gateway) asks each one and joins the answers. | F05b D1, D4 — faculty list + mentored clubs, admin stats | "How do you show data from two services on one page?" |
| Service discovery | Services register their address under a name; callers look the name up instead of using fixed URLs. | F06 — `discovery-server` (Eureka) | "How do services find each other when instances come and go?" |
| Heartbeat and lease | A registration lasts only as long as the instance keeps renewing it; no renewal → removed. | F06 §2, D4 — 30 s heartbeat, 90 s lease | "How does a registry notice that an instance crashed?" |
| Client-side registry cache | Each caller keeps its own copy of the registry, so it keeps working when the registry is down (availability over consistency). | F06 D1 | "What happens to your system when Eureka goes down?" |
| Self-preservation | When many heartbeats stop at once, assume a network problem and keep the registrations. | F06 D5 — `EUREKA_SELF_PRESERVATION` | "Why does Eureka sometimes keep dead instances listed?" |
