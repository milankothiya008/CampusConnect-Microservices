# F03 — Forgot and change password (user-service)

> Status: **IMPLEMENTED** on branch `feature/F03-password-reset`, 2026-12-25.
> SRS: R1.6 (forgot password), R1.7 (change password), S10 (no account enumeration), S12 (audit log).

## Think first
1. "Forgot password" for an email with no account: what should the answer be, and why?
2. The code is right. Why not let the client send code + new password in one request?
3. Two requests use one reset token at the same moment. How many passwords get set?
4. You change your password because your laptop was stolen. What must happen to the laptop?

Compare with D1, D2, D3 and D4.

---

## 1. Endpoints
| Method and path | Auth | Answer |
|---|---|---|
| `POST /api/v1/auth/password-reset/request {email}` | none | **202** always, `{codeExpiresInSeconds, resendAvailableInSeconds}` |
| `POST /api/v1/auth/password-reset/verify {email, code}` | none | 200 `{resetToken, expiresInSeconds: 900}` or 400 `VERIFICATION_FAILED` |
| `POST /api/v1/auth/password-reset/complete {resetToken, newPassword}` | none | 200, or 400 `RESET_SESSION_EXPIRED` |
| `POST /api/v1/users/me/password {currentPassword, newPassword}` | Bearer | 200 = a new session (like login) + `cc_refresh` cookie |
| `GET /api/v1/admin/audit-events?targetId=&page=&size=` | ADMIN | page of audit entries, newest first |

## 2. Decisions

**D1 — No account enumeration.**
- Options:
  - (a) "No account for this email."
  - (b) The same answer for every email.
- Choice: **(b)**.
- Why: (a) lets anyone test which emails are registered.
- How:
  - The code's subject is `sha256(email)`, not the user id, so an unknown email gets the same Redis keys, the same 60 s resend limit and the same 5-per-hour cap.
  - For an unknown or deactivated account, `checkAndRecordSend` applies the limits and sends nothing.
  - `verify` has one error for every failure, with no "attempts left" detail.
- Trade-off: a user who typed the wrong email just sees nothing arrive.

**D2 — The code becomes a short reset session.**
- Options:
  - (a) Code + new password in one request.
  - (b) Code → reset token (15 min) → new password.
- Choice: **(b)**, as SRS R1.6 asks.
- How:
  - The token is 32 random bytes, kept in Redis only as its SHA-256 hash, key `pwreset:session:<hash>` → user id, with a TTL.
  - It travels in the JSON body, never in a URL (history, logs, Referer).
- Trade-off: one more request.

**D3 — The token works once, even under a race.**
- `complete` uses Redis `GETDEL`: read and delete in one atomic step.
- Of 8 parallel requests, exactly 1 gets the user id (tested).
- No lock or transaction needed.

**D4 — What a new password ends.**
- Reset:
  - every session ends (`endAllSessions`), so whoever knew the old password is out;
  - the login lock-out is cleared, because guessing may have caused it;
  - an audit entry is written;
  - the user signs in again.
- Change, while signed in:
  - checks the current password;
  - **shares the login counter** (5 per 15 min), because someone with a stolen access token could otherwise guess passwords here;
  - refuses the same password (`PASSWORD_UNCHANGED`);
  - ends every session and returns a **new one for this device**, so the stolen laptop is out and the user isn't.
- Ending the sessions also lists them as ended, so the gateway refuses their access tokens at once (F02 D10); only this device's new session works.

**D5 — Audit log (SRS S12).**
- `audit_events`: who (`actor_id`), what (`action`), when (`occurred_at`), target (`target_type`, `target_id`), `from_state` → `to_state`.
- Insert-only; indexed on `target_id` and `occurred_at`.
- Written right after the change, with no transaction. Trade-off: a crash in between loses one entry; F09 (outbox) closes that gap.

**D6 — One password rule.**
- `@ValidPassword` (8–72 characters and at most 72 UTF-8 bytes: BCrypt's limit, F01 D15) is used by registration, reset and change.

## 3. Also in this branch
- All stored times are `Instant` (UTC), not `LocalDateTime`.
- `created_by` and `updated_by` are filled from the signed-in user (`AuditorAware`).
- `/api/v1/admin/**` requires the ADMIN role.
- Bad query parameters get 400 `INVALID_PARAMETER`.
- `UserBlock` was removed: blocking belongs to chat-service (SRS R14.4).
- `PageResponse` + `Paging` give one list shape, with page size capped at 100.

## 4. Tests (12)
- `PasswordResetTest` (8): whole flow; same answers with or without an account, no email sent; 5 wrong codes; single use + 15-min TTL + hash-only key; 8 parallel completes → 1 winner; reset clears the lock-out; deactivated account gets no code; password rules.
- `ChangePasswordTest` (4): other devices out, this one stays; guessing limited; same or short password refused; needs sign-in.
