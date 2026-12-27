# F05 — Profile, photo and people search (user-service)

> Status: **IMPLEMENTED** on branch `feature/F05-profile`, 2026-12-25.
> SRS: R1.8 (manage profile), R1.9 (search people), S6 (uploads), S9 (privacy).

## Think first
1. A user edits their name while the admin deactivates them. Can the edit switch the account back on?
2. Should a 5 MB photo travel browser → our service → storage, or browser → storage?
3. The browser says "my photo is at version 17". How can we know that is true?
4. What may a stranger see about you? What may they never see?

Compare with D1–D4.

---

## 1. Endpoints (all need a signed-in user)
| Method and path | Answer |
|---|---|
| `GET /api/v1/users/me`, `PATCH /api/v1/users/me {name?, phone?, emailPreference?, theme?}` | my full profile |
| `GET /api/v1/users/{id}` | public profile; 404 for the admin, deactivated and unknown accounts |
| `GET /api/v1/users?name=&page=&size=` | public profiles; at least 2 letters. F05b adds `email`, `role`, `department` for pickers |
| `POST /api/v1/users/me/avatar/upload-ticket` | `{uploadUrl, fields, expiresInSeconds: 3600}` |
| `PUT /api/v1/users/me/avatar {version, signature}` | my profile with `avatarUrl`; 400 `INVALID_UPLOAD` |
| `DELETE /api/v1/users/me/avatar` | my profile without a photo |

## 2. Decisions

**D1 — A profile edit writes only the profile fields.**
- Before, `save(user)` wrote the **whole** document it had read. An edit running at the same moment as a deactivation (F04) or a password reset (F03) wrote the old `is_active` or password hash back.
- Now `saveProfile` uses `$set` on name, phone, email preference and theme only. The test recreates the race step by step.
- The same rule applies everywhere: password, status and photo each have their own one-field update.

**D2 — Theme and phone (R1.8).**
- `theme`: `LIGHT`, `DARK` or `SYSTEM`. New accounts get `SYSTEM`; older accounts with none stored show `SYSTEM` (mapper default).
- Phone: `null` means unchanged, and `""` is refused by validation. So it can be changed but never removed. Uniqueness → 409.

**D3 — Photos: signed direct upload to Cloudinary (S6).**
- Options:
  - (a) Upload through our service.
  - (b) The browser uploads straight to Cloudinary with our signature.
- Choice: **(b)**. The file never passes through user-service: no memory or bandwidth used here, and nothing big to scale.
- Steps:
  1. **Ticket:** we sign `public_id=campusconnect/avatars/<userId>`, `allowed_formats=jpg,png,webp`, `transformation=c_limit,h_1024,w_1024`, `overwrite=true` and `timestamp` (SHA-1 + API secret, Cloudinary's scheme). Cloudinary refuses a changed field, another format, or a timestamp more than 1 hour old.
  2. **Upload:** the browser sends the file and the fields to `uploadUrl`.
  3. **Confirm:** the browser sends Cloudinary's `version` and `signature`. Only Cloudinary and we know the secret, so a matching `sha1(public_id, version + secret)` proves the image was really stored, **under this user's id**. Another user's upload or a made-up one gets `INVALID_UPLOAD`.
- The saved URL shows 256×256 around the face (`c_fill,g_face`) in the best format for each browser (`f_auto,q_auto`). The version in the URL changes with each upload, so no cache shows the old photo.
- Removing a photo clears the URL, then deletes the image with Cloudinary's signed `destroy` (best effort: a failure is only logged).
- Not configured (no `CLOUDINARY_*`): the service still runs; only photo uploads answer 503 `MEDIA_NOT_CONFIGURED`.
- **Honest limit on size:** a signed upload has no per-upload byte limit. The original is capped by the Cloudinary account's limit (10 MB on the free plan), and what is **stored** is scaled down to at most 1024×1024. The client should also check the size before uploading.
- Cropping (R1.8) happens in the browser before the upload; the display URL crops again around the face.

**D4 — Privacy (S9) and search (R1.9).**
- Public profile: id, name, role, department, batch, photo. **Never** email, phone or settings. It is a separate DTO, so a new `User` field can't leak by accident.
- The admin and deactivated accounts have no public profile; they get the same 404 as an unknown id.
- Search: active students and faculty only, name contains the text in any case (`Pattern.quote`, as in F04 D4), at least 2 letters (one letter would list almost everyone), paged.
- Clubs and achievements belong to club-service; a client gets them from there by user id.

## 3. Tests (18)
- `ProfileTest` (7): theme default, change, invalid value; phone can't be removed but can change; the race of D1; phone uniqueness; public profile without private fields; no public profile for the admin, deactivated or unknown accounts; search (any case, no admin, no inactive, `.*`, too short, needs sign-in).
- `AvatarTest` (4): ticket fields and signature, secret never sent; genuine upload → URL; another user's or a forged signature refused, bad format → validation error; remove → URL cleared + image deleted.
- `CloudinarySignerTest` (3, no Spring): Cloudinary's documented example signature; response signature for exactly one public id, version and secret; not configured → 503, secret hidden in `toString`.
