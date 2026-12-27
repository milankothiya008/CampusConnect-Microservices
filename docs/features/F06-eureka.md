# F06 — Eureka service discovery (discovery-server)

> Status: **IMPLEMENTED** on branch `feature/F06-eureka`, 2026-12-28, waiting for your review (not committed).
> Architecture: the "Eureka" piece of the infrastructure. Needed by F07: the gateway finds services by name.

## Think first
1. user-service runs on two machines. How does the gateway learn both addresses, and what happens when one crashes?
2. A service is killed with no warning. Who tells Eureka it's gone?
3. Anyone on the network can call Eureka's REST API. What could an attacker do with it?
4. Eureka is down for 5 minutes. Do running services stop finding each other?

Compare with D1–D6.

---

## 1. What runs where
| Piece | Port | Found by |
|---|---|---|
| config-server | 8889 | fixed URL (`CONFIG_SERVER_URL`) |
| discovery-server (Eureka) | 8761 | fixed URL (`EUREKA_HOST`) |
| user-service, later every service | 8081… | **name**, through Eureka (`USER-SERVICE`) |

- Dashboard: http://localhost:8761. The browser asks for `EUREKA_USERNAME` and `EUREKA_PASSWORD` from `infrastructure/discovery-server/.env`.
- REST API (what clients use): `GET /eureka/apps`, `POST /eureka/apps/{APP}` (register), `PUT …/{id}` (heartbeat), `DELETE …/{id}` (leave).

## 2. How it works
1. **Register:** on start, user-service sends its name, IP, port and status to Eureka.
2. **Heartbeat:** every 30 s it renews its *lease*. No heartbeat for 90 s → the lease expires and Eureka removes the instance (checked every 60 s).
3. **Fetch:** callers (the gateway, F07) download the registry every 30 s and **keep a local copy**. They pick an instance from it themselves (client-side load balancing).
4. **Leave:** a normal stop sends `DELETE`, so the instance disappears at once.

## 3. Decisions

**D1 — Eureka.**
- Options:
  - (a) Fixed URLs in configuration.
  - (b) Eureka.
  - (c) Consul.
  - (d) Kubernetes DNS.
- Choice: **(b)**. It's a plain Spring Boot app, part of Spring Cloud, and it's what the architecture plan names.
- (a) breaks as soon as a service runs twice or moves.
- Trade-off: on Kubernetes we would use its built-in discovery and drop Eureka.
- Eureka prefers availability: every client keeps its last copy of the registry. If Eureka is down, running services keep calling each other with the addresses they know. Only new instances stay invisible until it's back. (Answer to question 4.)

**D2 — Config first; Eureka stands alone.**
- Services find config-server and Eureka by fixed URLs, and everything else by name.
- discovery-server does **not** read its settings from config-server: the phone book must start even when config-server is down, and its few settings live in its own `application.yml`.
- The placeholder `discovery-server.yml` was removed from the config repo.
- The shared client settings (Eureka URL, health check, IP) are in the config repo's `application.yml`, so every future service gets them without copying.

**D3 — Eureka needs a password (HTTP Basic).**
- Open Eureka lets anyone on the network register a fake `USER-SERVICE`. The gateway would then send users' requests, **with their JWTs**, to the attacker. It also lets anyone remove real instances. (Answer to question 3.)
- Every request needs `EUREKA_USERNAME` and `EUREKA_PASSWORD`. Clients put them in the Eureka URL: `http://user:pass@host:8761/eureka/`. So the password uses letters and digits only.
- CSRF protection is off for `/eureka/**` only. Clients are programs that send no CSRF token, and CSRF only protects browsers with a session. The test proves it: with CSRF on, registration fails.
- `/actuator/health` is open, for Docker health checks in F08.
- Production also keeps Eureka on a private network, never on the internet.

**D4 — Instances report their real health.**
- `eureka.client.healthcheck.enabled: true`: user-service sends the status of its actuator health check. If MongoDB or Redis is down, it shows **DOWN** and the gateway stops sending it requests.
- Without it, Eureka only knows "the process sends heartbeats", even when every request fails.
- How long until a dead instance is gone:
  - normal stop → at once (`DELETE`);
  - crash → up to 90 s (lease) + 60 s (eviction check) + 30 s (callers' copy), about 3 minutes. (Answer to question 2.)
- F07's gateway will retry on another instance to cover that window. We keep Eureka's default timings: they're tested at scale, and shorter ones only add load.

**D5 — Self-preservation: off locally, on in production.**
- When many heartbeats stop at once, Eureka assumes a network problem rather than mass death, and stops removing instances.
- With only 1–2 local instances it switches on almost at once, and crashed services would stay listed. So the default is off.
- Production sets `EUREKA_SELF_PRESERVATION=true`, the same pattern as the secure cookies.

**D6 — user-service registers but doesn't fetch.**
- `fetch-registry: false`: user-service calls no other service, so downloading the registry every 30 s would be wasted work. A service that calls others turns it on.
- `prefer-ip-address: true`: register the IP, not the host name. In Docker (F08) a container's host name can't be resolved by others, but its IP can be reached.
- One Eureka instance is enough for now. Production would run two that copy each other (*peer replication*), so the phone book itself can fail.

**Changed in user-service**
- `pom.xml`: the Eureka client dependency was commented out. It is now active.
- `application.yaml`: the switches that turned discovery off are gone; `fetch-registry: false` (D6).
- `application-test.yaml`: Eureka stays off in tests, so tests never need a running discovery-server.
- `.env` / `.env.example`: `EUREKA_USERNAME`, `EUREKA_PASSWORD`.
- Config repo `application.yml`: the shared client settings (D2). The config repo is a separate git repository: its changes are not committed either.

## 4. Run it
1. `docker compose up -d` in `services/user-service` (MongoDB, Redis, Mailpit).
2. config-server with the `native` profile.
3. **discovery-server**: in IntelliJ, open `infrastructure/discovery-server/pom.xml` → *Add as Maven Project*, then run the `discovery-server` run configuration.
4. user-service. After about 30 s the dashboard shows `USER-SERVICE` with status `UP`.

On Windows the registered IP may belong to a virtual network adapter (for example `172.29.x.x`, Hyper-V/WSL). It is still this computer, so local callers reach it. Checked on 2026-12-28: `http://172.29.32.1:8081/actuator/health` → `UP`.

**Break it:**
- Stop user-service normally: it disappears at once.
- Start a second copy with `--server.port=8091`: two instances under `USER-SERVICE`. This is what lets the gateway share the load, and it works because user-service is stateless (sessions live in Redis and MongoDB).
- `docker stop campusconnect-redis`: within about 30 s user-service turns **DOWN** in the dashboard. Start Redis again: it turns `UP` (measured on 2026-12-28: DOWN after 25 s, UP again after 45 s).

## 5. Tests (3 new)
- `DiscoveryServerTest` (real HTTP on a random port):
  - with the password, a service registers (`POST` → 204) and is found;
  - without the password, or with a wrong one, reading, registering and the dashboard all get 401;
  - health is open and `UP`.
- user-service: Eureka is off in the `test` profile; all 140 tests still pass.
- Checked by hand on 2026-12-28 with all three running: user-service registered as `UP`; 401 without the password; the Redis test above.
