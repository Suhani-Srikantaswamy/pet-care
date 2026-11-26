# PawCare – Demo Guide (presentation day)

Every option below was run on the Minikube cluster and works. Pick **one per rubric item** and keep the others as backup if the examiner asks for more.

---

## 0. Before the examiner arrives (≈ 3 min)

```bash
open -a Docker                      # 1. start Docker Desktop, wait until it says "running"
minikube start                      # 2. start the cluster (all pods come back by themselves)
kubectl get pods -n petcare         # 3. wait until all 11 pods show 1/1 Running
./scripts/port-forward.sh           # 4. keep this terminal open (auto-reconnects)
```

| What | Link | Login |
|---|---|---|
| **Web app** | http://localhost:8080 | Admin: `admin@petcare.com` / `admin123` · Owner: `demo.owner@petcare.com` / `demo123` (or click the demo buttons on the login page) |
| Eureka dashboard | http://localhost:8761 | – |
| RabbitMQ console | http://localhost:15672 | `petcare` / `petcare123` |

Keep 3 terminal tabs ready: **(1)** port-forward, **(2)** commands, **(3)** `kubectl get pods -n petcare -w` (live pod view, great to have on screen during resilience).

> Want fresh data (original ratings, no old bookings)? `./scripts/cleanup.sh --wipe-data && ./scripts/deploy.sh` (~2 min), then restart `port-forward.sh`.

---

## 1. Services + Gateway + Eureka (must-have)

| # | How to show it | What they see |
|---|---|---|
| A | Open **http://localhost:8761** | Eureka lists `API-GATEWAY, USER-SERVICE, CARETAKER-SERVICE, BOOKING-SERVICE, NOTIFICATION-SERVICE` all **UP** |
| B | Web app → log in as admin → **Overview → Service health** | All 5 services UP, refreshed live every 15 s |
| C | `kubectl get deploy,svc -n petcare` | 6 app deployments + 4 Postgres + RabbitMQ; only the gateway (30080) and dashboards are exposed |

**Say:** "Clients only talk to the gateway on 8080. It looks services up by name in Eureka (`lb://booking-service`), so no IPs are hard-coded."

---

## 2. Deployment on Minikube — 5 marks

| # | How to show it | What they see |
|---|---|---|
| A | `kubectl get pods -n petcare -o wide` | 11 pods Running, 0 restarts |
| B | **Self-healing:** `kubectl delete pod -n petcare -l app=notification-service` then `kubectl get pods -n petcare -w` | Kubernetes immediately starts a replacement pod; the app keeps working |
| C | **Deploy from scratch, live:** `./scripts/cleanup.sh --wipe-data && ./scripts/build-images.sh && ./scripts/deploy.sh` (~4 min) | Namespace, ConfigMap, Secret, PVCs, init-containers, probes — everything comes up by itself |
| D | Open `k8s/07-booking-service.yaml` | init containers (wait for DB/RabbitMQ/Eureka), readiness/liveness probes, env from ConfigMap + Secret |

---

## 3. Database per service + JPA — 4 marks

| # | How to show it | What they see |
|---|---|---|
| A | Each service has its **own PostgreSQL** — run all four: <br>`kubectl exec -n petcare deploy/user-db -- psql -U petcare -d user_db -c '\dt'`<br>`kubectl exec -n petcare deploy/caretaker-db -- psql -U petcare -d caretaker_db -c '\dt'`<br>`kubectl exec -n petcare deploy/booking-db -- psql -U petcare -d booking_db -c '\dt'`<br>`kubectl exec -n petcare deploy/notification-db -- psql -U petcare -d notification_db -c '\dt'` | `users, pets` / `caretakers` / `bookings` / `notifications` — no shared tables |
| B | **Live insert:** register a new user in the web app, then <br>`kubectl exec -n petcare deploy/user-db -- psql -U petcare -d user_db -c 'select id,name,email,role from users order by id desc limit 3'` | The new row appears in user_db only |
| C | **Persistence (PVC):** `kubectl delete pod -n petcare -l app=user-db`, wait ~20 s, log in again | Data survives the database pod being killed |
| D | JPA code: `booking-service/.../repository/BookingRepository.java` | derived queries (`findByOwnerIdOrderByStartTimeDesc`) + a JPQL `@Query` for overlap detection |

---

## 4. Cross-service communication (1 sync + 1 async) — 4 marks

**Synchronous (REST via OpenFeign + Eureka)** – booking-service calls caretaker-service and user-service *while you wait*:

| # | How to show it | What they see |
|---|---|---|
| A | Owner → **Find care → Book** any caretaker | Booking is instantly **Confirmed** with the caretaker's name and **price** — both came from caretaker-service |
| B | Admin → **Caretakers** → switch a caretaker to **Paused**; owner refreshes **Find care** | That caretaker shows **Busy** and can't be booked (availability is checked at booking time) |
| C | `./scripts/demo-flow.sh` step 5 | 201 booking, **409** double-booking, **400** "pet does not belong to you" (ownership checked in user-service) |

**Asynchronous (RabbitMQ events)** – booking-service publishes, other services react later:

| # | How to show it | What they see |
|---|---|---|
| A | Make a booking → click the **🔔 bell** | "Booking #… confirmed" notification created by notification-service from the event |
| B | Bookings → **Mark completed** → give **2 ★** → back to **Find care** | Caretaker's rating and review count change (caretaker-service consumed `BOOKING_REVIEWED`) |
| C | RabbitMQ console → **Queues** | `notification.booking.queue` and `caretaker.review.queue`, each with 1 consumer and message rates |

---

## 5. Resilience — 4 marks

| # | How to show it | What they see |
|---|---|---|
| A | **Script:** `./scripts/demo-resilience.sh` (~3 min) | caretaker-service down → 503 fallback, others 200, booking accepted **202 pending**, circuit breaker **OPEN**, auto-**confirmed** after recovery; notification-service down → booking still works, message waits in queue, delivered after recovery |
| B | **In the browser (most impressive):** logged in as owner on *Find care*, run <br>`kubectl scale deploy/caretaker-service -n petcare --replicas=0` | Top-bar pill turns **red "1 service down"**, warning banner but caretaker list still shown, My pets/Bookings still work. Book someone → **"Pending check"**. Then <br>`kubectl scale deploy/caretaker-service -n petcare --replicas=1` → within ~1–2 min the booking turns **Confirmed** with its price |
| C | **Queue holds messages:** `kubectl scale deploy/notification-service -n petcare --replicas=0`, make a booking, show RabbitMQ console (*Ready = 1*), then `--replicas=1` | The message is delivered after restart — no notification lost |
| D | Circuit-breaker state: <br>`kubectl get --raw "/api/v1/namespaces/petcare/services/booking-service:8083/proxy/actuator/circuitbreakers"` | `state: OPEN / CLOSED`, failed calls, failure rate |

> Always scale back to `--replicas=1` afterwards. Wait ~30 s after a service comes back before the next demo.

---

## 6. Security (authentication at the gateway) — 3 marks

First get an owner token (terminal):
```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"demo.owner@petcare.com","password":"demo123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['token'])")
```

| # | How to show it | What they see |
|---|---|---|
| A | `curl -i localhost:8080/api/bookings` and `curl -i localhost:8080/api/bookings -H "Authorization: Bearer fake.token.here"` | **401** JSON from the gateway — the request never reaches booking-service |
| B | Header spoofing: `curl -i -X POST localhost:8080/api/caretakers -H "Authorization: Bearer $TOKEN" -H "X-User-Role: ADMIN" -H 'Content-Type: application/json' -d '{"name":"Hacker","serviceType":"GROOMING","city":"X","pricePerHour":1}'` | **403** — the gateway strips the fake header and uses the role from the signed JWT |
| C | Passwords are BCrypt-hashed: `kubectl exec -n petcare deploy/user-db -- psql -U petcare -d user_db -c 'select email, password_hash from users limit 3'` | `$2a$10$…` hashes, never plain text. Also: owner and admin see **different apps** in the browser |
| D | `./scripts/demo-flow.sh` step 1 | Both 401 cases printed |

---

## 7. JUnit testing (must-have)

| # | How to show it | What they see |
|---|---|---|
| A | `export JAVA_HOME=$(/usr/libexec/java_home -v 17) && mvn test` | **74 tests, 0 failures** across all modules |
| B | `mvn -pl booking-service test` | only booking-service tests (service, repository, controller) |
| C | Open a test, e.g. `booking-service/src/test/java/com/petcare/booking/service/BookingServiceTest.java` | Mockito unit tests; `@DataJpaTest` repo tests; `@WebMvcTest` controller tests; gateway `JwtAuthenticationFilterTest` |

---

## 8. Suggested 8-minute flow

1. Eureka dashboard (30 s) → `kubectl get pods` (30 s)
2. Web app as **owner**: add pet → book → bell notification (sync + async) (2 min)
3. Complete + 2★ review → rating changes (async #2) (1 min)
4. **Resilience in the browser** (option 5-B) with `kubectl get pods -w` on screen (2 min)
5. Security curls 6-A and 6-B (1 min)
6. Admin console tour: Overview, Bookings, Caretakers (pause one), Users (1 min)
7. `mvn test` result or `\dt` of the four databases (30 s)

## If something goes wrong

| Problem | Fix |
|---|---|
| Page won't load | Is `./scripts/port-forward.sh` still running? Re-run it. |
| "Cannot connect to the Docker daemon" | Start Docker Desktop and wait; if it hangs, quit and reopen it. |
| A route returns 503 right after starting | Services are still registering in Eureka — wait 30–60 s. |
| Pod stuck not Ready | `kubectl rollout restart deploy/<name> -n petcare` |
| Done for the day | `minikube stop` (frees ~6 GB RAM) |
