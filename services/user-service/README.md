# user-service

Accounts, sign-in, profiles, departments and batches for CampusConnect.

## Code layout: feature first, then layer

```
com.campusconnect.userservice
└── <feature>/
    ├── controller/   REST endpoints, cookies
    ├── service/      business rules
    ├── repository/   MongoDB repositories, Redis stores
    ├── model/        MongoDB documents, enums, value objects, results passed between classes
    ├── dto/          JSON request and response bodies
    ├── mapper/       MapStruct: model → dto
    ├── config/       settings (@ConfigurationProperties), beans, startup seeders
    └── validation/   custom validation annotations
```

A feature only has the folders it needs. Every class sits in one of these folders, so a path can be guessed:
`auth/controller/AuthController`, `user/repository/UserRepository`, `password/dto/ChangePasswordRequest`.

## Features

| Feature | What it does | Endpoints |
|---|---|---|
| `registration` | sign up with the university email, verify the code | `/api/v1/auth/register`, `/verify-email`, `/resend-verification` |
| `auth` | login, refresh, logout; signs JWTs (RS256) and publishes the public key | `/api/v1/auth/login`, `/refresh`, `/logout`, `/logout-all`, `/.well-known/jwks.json` |
| `password` | forgot password, change password | `/api/v1/auth/password-reset/**`, `/api/v1/users/me/password` |
| `user` | my profile, people search and pickers | `/api/v1/users/me`, `/api/v1/users` |
| `media` | profile photo upload (Cloudinary) | `/api/v1/users/me/avatar/**` |
| `university` | departments, batches, university email rules | `/api/v1/departments`, `/api/v1/batches` |
| `admin` | admin account, account list with filters, activate or deactivate users, user stats | `/api/v1/admin/users/**`, `/api/v1/admin/stats/users` |
| `audit` | who changed what, when | `/api/v1/admin/audit-events` |
| `verification` | one-time codes, shared by registration and password reset | none |
| `common` | shared by every feature (see below) | none |

## `common/`

| Folder | Holds |
|---|---|
| `api/` | the response envelope (`ApiResponse`, `ApiErrorResponse`), paging |
| `error/` | `ErrorCode`, `BusinessException`, the exception handlers |
| `config/` | security, async mail pool, password encoder, rate limit, Mongo auditing |
| `ratelimit/` | `RateLimiter` (Bucket4j in Redis) |
| `mail/` | `SmtpMailer` |
| `model/` | base classes for documents (created/updated, soft delete) |
| `util/` | hashing, random tokens, email normalising |
| `web/` | cookie settings |

## Where do I look?

| I want to… | Go to |
|---|---|
| add or change an endpoint | `<feature>/controller/` |
| change a business rule | `<feature>/service/` |
| change a database query | `<feature>/repository/` |
| change what the API returns | `<feature>/dto/` + `<feature>/mapper/` |
| change a setting | `src/main/resources/application.yaml` + `<feature>/config/` |
| add an error code | `common/error/ErrorCode` |
| change which URLs are public | `common/config/SecurityConfig` |
| change a rate limit | the setting in `application.yaml`; the code is in `common/ratelimit/` |

Tests mirror the features: `src/test/java/.../<feature>/`. Shared test helpers are in `support/`.
Design decisions: `docs/features/F01`–`F05`.

## Try it

Postman collection: `postman/user-service.postman_collection.json` (to run it locally, import the git-ignored `postman/user-service.local.postman_collection.json`, which already holds the admin password). Step-by-step guide with breakpoints: `docs/guides/user-service-postman-walkthrough.md`.
