# F02 — Login & sessions (user-service)

> Status: **IMPLEMENTED** on branch `feature/F02-login-sessions`, 2026-12-25.
> SRS: login and logout (the requirement ids will be added when the SRS is updated).

## Think first
1. A JWT can't be "deleted". How do you sign someone out, or block a stolen token?
2. event-service must check our tokens. With HS256 it needs our secret. What is wrong with that?
3. A thief copies a refresh token. Both the thief and the user use it. How can the server notice?
4. Two browser tabs refresh at the same moment with the same token. Is that theft?
5. Attackers try 1,000 passwords for one account, 100 at a time in parallel. What stops them?

Compare with D3, D5, D7 and D8.

---

## 1. Scope
Login, access token, refresh, logout, logout everywhere, brute-force limit. Password reset is F03.

## 2. What was wrong (verified in the old code)
| Problem | Effect |
|---|---|
| HS256 with one shared secret | Every service that checks tokens could also **create** them. |
| No `iss`/`aud`, no `kid` | A token for another system could be accepted; keys can't be rotated. |
| Hand-written JWT filter, 7 of 9 `JwtService` methods unused | Our own security code instead of Spring's tested one. |
| Rotation without reuse detection; `replacedByTokenHash` never read | A stolen refresh token works until it expires. |
| Refresh token in the JSON body | Readable by page JavaScript: one XSS bug steals a 7-day session. |
| No limit on wrong passwords | Unlimited guessing. |
| `@Transactional` + a Mongo transaction manager for single-document writes | Needs a replica set, adds cost, and isn't needed (D6). |
| No TTL index, `LocalDateTime` | Old tokens pile up forever; times depend on the server's time zone. |
| 0 tests for refresh and logout | — |

## 3. HLD
```
             login (email + password)
 Browser ─────────────────────────────▶ user-service ── signs with PRIVATE key
    ▲   ◀── access token (body, 15 min)        │
    │   ◀── cc_refresh cookie (HttpOnly, 7 d)  │ GET /.well-known/jwks.json (PUBLIC keys)
    │                                          ▼
    └── Authorization: Bearer … ──▶ any service: checks signature, iss, aud, exp itself
```
user-service is the only **issuer**. Every service (user-service included) is a **resource server**: it checks tokens on its own, with no call to user-service per request. That is what keeps them independent and stateless.

## 4. Decisions

### D1 — Spring Authorization Server, Keycloak, or our own login?
- **Options:** Keycloak (a separate identity server) · Spring Authorization Server (full OAuth2/OIDC) · our own login endpoint that issues standard JWTs.
- **Choice:** our own login, with **standard tokens** (JWT, RS256, JWKS).
- **Why:** one first-party frontend, email + password only; OAuth2 flows (redirects, clients, consent) solve problems we don't have. The token format is the standard one, so moving to Keycloak later changes only the issuer, not the other services.
- **Trade-off:** we maintain the login code (≈ 10 small classes, all tested).

### D2 — Checking tokens: Spring's resource server
`spring-boot-starter-security-oauth2-resource-server` replaces jjwt and our filter. Every service uses the same few lines (`SecurityConfig`), and the checks are Spring's tested code, not ours.

### D3 — RS256 instead of HS256
- **HS256:** one secret signs *and* checks. Every service that checks could forge tokens.
- **RS256:** the private key signs (only user-service has it); the public key checks (anyone may have it, published at `/.well-known/jwks.json`, RFC 7517).
- **Trade-off:** RSA signing is slower than HMAC (≈ 1 ms). That's irrelevant at one signature per login or refresh.

### D4 — One key, with an id (`kid`)
- One RSA key pair; `JWT_KEY_ID` is written as `kid` in every token. Other services see a new `kid` and fetch our JWKS again at once.
- **Changing the key:** give it a new id and restart. Tokens signed with the old key are refused once; clients refresh with their refresh token (MongoDB, not RSA), so **nobody is signed out**.
- *Simplified on 2026-12-26:* no `previous-keys` list any more. It only avoided that one extra refresh. Add it back when several instances must change keys with zero 401s (3-phase rotation).

### D5 — Access token: short and minimal
15 minutes. Claims: `iss`, `aud`, `sub` (user id), `role`, `department`, `batch` (students only), `sid` (session id, D10), `iat`, `exp` (SRS R1.4). No `jti`: nothing needs a per-token id. **No email or name:** a JWT is only base64, so anyone holding it can read it.
Department and batch come from the email address, which never changes, so they can't go out of date. Other services use them for rules like "this drive is for CE, batch 24" without calling user-service.
**Every service checks:** RS256 signature by the public key, `exp`, `iss`, `aud`. **The API gateway also checks** that the `sid` session hasn't ended (D10).

### D10 — Sign-out works at once (added 2026-12-26)
- **Problem:** a JWT can't be deleted. Before, logout ended the refresh session, but the access token kept working for up to 15 minutes.
- **Options:**
  - (a) Accept the 15 minutes.
  - (b) A per-token denylist (`jti`).
  - (c) A per-session list: the token carries its session id (`sid`).
- **Choice: (c).** Ending a session is what logout, logout-all, a password change or reset, deactivation and reuse detection all do. One list covers them all, per device.
- **Who does what:**

  | Part | Job |
  |---|---|
  | user-service | **Signs** tokens (private key) · **publishes** the public key (JWKS) · **writes** `auth:ended-session:<sid>` when a session ends (`EndedSessionStore.markEnded`) |
  | API gateway (F07) | Checks the JWT, then **reads** `auth:ended-session:<sid>` once per incoming request (reactive Redis client). An ended session gets 401 in our error format. |
  | Every service, user-service too | Checks signature, `exp`, `iss`, `aud` with the public key, locally. No Redis. |

  - The Redis key lives 16 minutes (token lifetime + 60 s clock tolerance), then Redis deletes it by itself, so the list stays tiny.
  - One request through 3 services costs 1 Redis lookup, not 3.
- **Still stateless:** the list is in Redis, so every gateway instance sees it at once.
- **Until F07 is built:** a signed-out access token still works on direct calls for up to 15 minutes; refresh is refused at once. A deactivated account is refused at once anyway (`CurrentUserService`, 403).
- **Safety rules:**
  1. Services must be reachable only through the gateway: private network, no public ports, a NetworkPolicy in Kubernetes.
  2. Services still verify the signature themselves, and never trust a header such as `X-User-Id`. A call that skips the gateway then gains at most the last ≤15 minutes of a signed-out token.
- **Later, if traffic grows** (about 20,000+ requests per second): the gateway keeps a local copy of the list, updated by Redis Pub/Sub, so no Redis call is needed per request.

### D11 — Rate limits with Bucket4j, stored in Redis (added 2026-12-26)
- **Before:** two hand-written Lua scripts (`count-login-attempt.lua`, `reserve-send.lua`).
- **Now:** `common/ratelimit/RateLimiter.tryConsume(key, limit, period)` on Bucket4j (`bucket4j_jdk17-lettuce`). One token per attempt; all tokens come back at once when the period ends (`refillIntervally`), like a fixed window.
- **Redis, not memory:** every instance shares one count, and a restart doesn't reset it. Updates are compare-and-swap, so parallel requests can't take more tokens than exist.
- **Keys delete themselves** 10 s after the bucket would be full again (`basedOnTimeForRefillingBucketUpToMax`).
- **Used for:** login attempts (D8), the 60 s code cooldown and the 5 codes per inbox per hour (F01 D9).
- **Not used for:** wrong guesses on one code (that count belongs to the code and dies with it, `verify-code.lua`) and the single-use reset session (GETDEL).
- **Trade-off:** one more dependency; bucket state is binary in Redis, so `redis-cli` can't show "3 attempts" any more.

### D6 — Refresh token: opaque, hashed, in MongoDB, no transaction
- 256 random bits, not a JWT: it means nothing outside our database. We store only its SHA-256 hash.
- **Session** = all tokens since one login (`session_id`). Idle timeout 7 days, absolute timeout 30 days.
- TTL index on `expires_at`: MongoDB deletes expired tokens by itself.
- **No transaction:** each step is one single-document write, in a safe order: (1) insert the next token, (2) mark the current one used **only if it is still unused** (atomic). A crash after (1) leaves the user signed in; losing at (2) deletes the next token.

### D7 — Rotation with reuse detection
Each refresh swaps the token. A used token that comes back means someone has a copy, so **the whole session ends** for thief and user alike, and the user signs in again.
**Grace period 10 s:** two tabs refreshing at the same moment would otherwise look like theft. Within 10 s the late request just gets 401 and the session goes on.

### D8 — Brute force: 5 attempts per email per 15 min, in Redis
A Bucket4j token bucket in Redis (`RateLimiter`, see D11) takes one token **before** the password is checked, so parallel guesses can't slip through (tested: 12 parallel → exactly 5 checked). It counts any email string, so it doesn't reveal which accounts exist. Success resets the count. Per-IP limits belong to the gateway (F07).
Same answer and same time for "no account", "wrong password", "disabled": an unknown email still runs one BCrypt check.
An address that is neither a student, faculty nor the admin address is refused **before** the counter and the lookup (SRS R1.4): no account can exist for it.

### D9 — Refresh token in an HttpOnly cookie
`cc_refresh`: `HttpOnly` (no JavaScript access), `Path=/api/v1/auth` (not sent with other calls), `Secure` and `SameSite` configurable (production: `Secure; SameSite=None`, because frontend and API are different sites).
**CSRF:** every data endpoint needs the bearer header, which browsers never add by themselves. A cross-site call to `/refresh` or `/logout` gains the attacker nothing: they can't read the answer.

## 5. LLD
```
auth/
├── controller/
│   ├── AuthController        login · refresh · logout · logout-all (HTTP only)
│   ├── JwksController        GET /.well-known/jwks.json
│   └── RefreshCookie         builds / clears cc_refresh
├── service/
│   ├── AuthService           orchestrates; password check; upgrades old hashes
│   ├── AccessTokenIssuer     the only place that decides a token's claims
│   ├── RefreshTokenService   start · rotate · end session · end all sessions
│   └── LoginAttemptLimiter   5 tokens per email per 15 min, via common/ratelimit/RateLimiter
├── repository/
│   ├── RefreshTokenRepository
│   └── EndedSessionStore     writes the Redis list of ended sessions; the gateway reads it (D10)
├── model/                    RefreshToken (document, TTL index), AccessToken, IssuedRefreshToken,
│                             RefreshTokenRotation, SignInResult
├── dto/                      LoginRequest, AuthResponse
└── config/
    ├── AuthProperties        app.auth.* (validated at startup)
    ├── TokenSigningKey       reads the private key (PEM or base64, ≥ 2048 bits), calculates the public key
    └── AccessTokenConfig     JwtEncoder, JwtDecoder (RS256, exp, iss, aud), role → ROLE_ converter
common/web/CookieSettings     shared by cc_reg and cc_refresh
common/util/Hashing           SHA-256 hex
```
Removed: `JwtService`, `JwtProperties`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `RotatedRefreshToken`, `RefreshTokenRequest`, `LogoutRequest`, `MongoTransactionConfig`, the `AuthenticationManager` bean, jjwt.

**MongoDB `refresh_tokens`:** `token_hash` (unique), `user_id`, `session_id` (indexed), `created_at`, `expires_at` (TTL), `session_expires_at`, `used_at`, `revoked_at`.
**Redis:** `login:attempts:<sha256(email)>`, expires with the window.

## 6. API contract
| Endpoint | Auth | Success |
|---|---|---|
| `POST /api/v1/auth/login` `{email, password}` | — | 200 `data: {accessToken, tokenType, expiresInSeconds, user}` + `Set-Cookie: cc_refresh` |
| `POST /api/v1/auth/refresh` (no body) | cookie | 200, same body + new cookie |
| `POST /api/v1/auth/logout` | cookie | 204, cookie cleared; also 204 if already signed out |
| `POST /api/v1/auth/logout-all` | bearer | 204, every session of the user ends |
| `GET /.well-known/jwks.json` | — | 200, RFC 7517 JSON (our only response without the envelope) |

| Error code | HTTP | When |
|---|---|---|
| `INVALID_CREDENTIALS` | 401 | wrong email, password, or disabled account |
| `TOO_MANY_LOGIN_ATTEMPTS` | 429 | more than 5 attempts in 15 min; `Retry-After` header |
| `INVALID_REFRESH_TOKEN` | 401 | no cookie, unknown, used, expired, revoked, or account disabled |
| `UNAUTHENTICATED` | 401 | missing, forged, expired or foreign access token; `WWW-Authenticate: Bearer` |

## 7. Tests (24 new)
- **AuthFlowTest (13, real MongoDB and Redis):** login and cookie attributes · token header and claims · same answer for wrong password and unknown email · only the right password reveals a deactivated account · rotation · refresh ignores an expired bearer · logout and logout-all end sessions · JWKS has no private parts · forged, unsigned, wrong-audience and expired tokens rejected · hash-only storage and TTL index · old password hash upgraded.
- **AuthBreakItTest (6):** 6th attempt refused even with the right password · success resets the count · 12 parallel guesses → exactly 5 checked · stolen token after the grace period ends the session · 8 parallel refreshes → exactly 1 winner and the session goes on · disabled account can't refresh.
- **TokenSigningKeyTest (5, no Spring):** public key calculated from the private key · PEM and base64 accepted · JWKS has the public half only · weak or broken key stops startup, without printing it · the private key never in `toString`.
- *Since D10:* logout lists this device's session as ended (16-minute TTL) and no other device's · logout-all, password change and reset, and deactivation list every session · a deactivated user is told why only with the right password.
- `support/Parallel`: the "same moment" helper, now shared with the registration race tests.

## 8. Configuration
- `application.yaml`: issuer, audience, lifetimes, limits.
- Config repo `user-service.yml`: `JWT_KEY_ID`, `JWT_PRIVATE_KEY`, `REFRESH_COOKIE_SECURE`, `REFRESH_COOKIE_SAME_SITE`.
- `.env.example` shows how to generate a key. The test key in `application-test.yaml` is used nowhere else.
- `iss` is a URN, not a URL: read it with `jwt.getClaimAsString("iss")`; `jwt.getIssuer()` expects a URL and throws.

## 9. Review checklist
- [ ] D3: why the private key never leaves user-service.
- [ ] D6: the order "insert next, then mark used", and why no transaction is needed.
- [ ] D7: reuse detection and the grace period.
- [ ] D9: why the refresh token isn't in the body.
