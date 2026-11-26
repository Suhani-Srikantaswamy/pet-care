# 🐾 PawCare: Pet-Care Booking Platform (Microservices)

Pet owners register, add their pets, browse caretakers (sitters, walkers, groomers, vets) with ratings and reviews, book a time slot, complete the booking, rate the caretaker, and get notified at every step. Admins manage the caretaker catalogue.
The platform is built as **6 Spring Boot microservices** and deployed on **Minikube**.

> 🎤 **Presenting?** See [DEMO_GUIDE.md](DEMO_GUIDE.md) for 2–4 ready-to-run demo options per rubric item.

---

## 1. Architecture

```
                         ┌──────────────────────────────┐
   Browser / curl ─────► │  api-gateway  :8080 (NodePort 30080)
                         │  • JWT authentication filter  │  ◄── SECURITY
                         │  • routing via Eureka (lb://) │
                         │  • circuit breaker + fallback │  ◄── RESILIENCE
                         └──────┬───────┬───────┬───────┬┘
                                │       │       │       │
             ┌──────────────────┘       │       │       └───────────────────┐
             ▼                          ▼       ▼                           ▼
   ┌──────────────────┐   ┌───────────────────┐ ┌──────────────────┐  ┌──────────────────────┐
   │ user-service     │   │ caretaker-service │ │ booking-service  │  │ notification-service │
   │ :8081            │   │ :8082             │ │ :8083            │  │ :8084                │
   │ owners, pets,    │   │ caretakers,       │◄┤ Feign (SYNC) +   │  │ consumes booking     │
   │ login → JWT      │   │ availability      │ │ circuit breaker  │  │ events, stores       │
   └────────┬─────────┘   └─────────┬─────────┘ └───┬─────────┬────┘  │ notifications        │
            ▼                       ▼               ▼         │       └───────▲──────┬───────┘
      [user-db]              [caretaker-db]   [booking-db]    │ publish       │      ▼
      PostgreSQL             PostgreSQL       PostgreSQL      ▼ (ASYNC)       │ [notification-db]
                                                     ┌──────────────────────┐ │  PostgreSQL
                                                     │ RabbitMQ             │─┘
                                                     │ petcare.booking.     │ queue: notification.booking.queue
                                                     │ exchange (topic)     │ binding: booking.#
                                                     └──────────────────────┘
            All services register with ► discovery-service (Eureka) :8761
```

| Service | Port | Database | Responsibility |
|---|---|---|---|
| `discovery-service` | 8761 | – | Eureka service registry |
| `api-gateway` | 8080 | – | Single entry point, **JWT check**, routing, circuit breakers, web UI |
| `user-service` | 8081 | `user_db` (PostgreSQL) | Register/login (issues JWT, BCrypt passwords), user profile, pets CRUD |
| `caretaker-service` | 8082 | `caretaker_db` (PostgreSQL) | Caretaker catalogue, search, availability (admin manages), **consumes review events** to keep ratings up to date |
| `booking-service` | 8083 | `booking_db` (PostgreSQL) | Bookings (no double-booking of a time slot), completion and reviews; **sync** calls to caretaker-service and user-service; **publishes async events** |
| `notification-service` | 8084 | `notification_db` (PostgreSQL) | **Consumes events** from RabbitMQ and stores user notifications |

**Tech stack:** Java 17, Spring Boot 3.3, Spring Cloud 2023 (Gateway, Netflix Eureka, OpenFeign, CircuitBreaker), Resilience4j, Spring Data JPA, PostgreSQL 16, RabbitMQ 3.13, JJWT, JUnit 5 + Mockito + AssertJ, Docker, Kubernetes (Minikube).

---

## 2. Requirement / rubric mapping

| Requirement | How it is met | Where to look |
|---|---|---|
| **≥3 services with a DB each, incl. gateway and discovery** | 4 business services, each with its **own PostgreSQL instance** (separate Deployment + PVC + Service), plus gateway and Eureka | `k8s/02-databases.yaml`, each `application.yml` |
| **JPA repositories** | `UserRepository`, `PetRepository`, `CaretakerRepository` (derived queries and a custom JPQL `@Query`), `BookingRepository`, `NotificationRepository` | `*/repository/*.java` |
| **JUnit testing** | **74 tests**: Mockito service tests, `@DataJpaTest` repository tests, `@WebMvcTest` controller tests, gateway JWT filter tests | `*/src/test/java` |
| **Minikube deployment** (5) | Namespace, ConfigMap, Secret, 4× PostgreSQL + PVC, RabbitMQ, 6 app Deployments with startup/readiness/liveness probes, init containers, resource limits, NodePort gateway | `k8s/`, `scripts/deploy.sh` |
| **Database per service** (4) | No service touches another's tables. They only talk over HTTP or RabbitMQ | `k8s/02-databases.yaml` |
| **Sync call + async event** (4) | **Sync:** `booking-service → caretaker-service` `GET /caretakers/{id}/availability` (availability + price) and `booking-service → user-service` `GET /pets/{id}` (pet must belong to the owner), both via OpenFeign + Eureka and each behind its own circuit breaker. **Async:** `booking-service` publishes `BOOKING_CREATED / CONFIRMED / REJECTED / CANCELLED / COMPLETED / REVIEWED` to a RabbitMQ topic exchange. `notification-service` consumes all of them (`booking.#`), and `caretaker-service` consumes `booking.reviewed` to recalculate the caretaker's average rating | `booking-service/.../client/CaretakerClient.java`, `.../messaging/BookingEventPublisher.java`, `notification-service/.../messaging/BookingEventListener.java` |
| **Resilience** (4) | (1) Gateway circuit breaker → friendly 503 fallback for the dead service only. (2) booking-service Resilience4j `@CircuitBreaker` → booking accepted as `PENDING_VERIFICATION` (HTTP 202) instead of failing. (3) Scheduled job **auto-confirms** pending bookings when caretaker-service recovers. (4) Durable RabbitMQ queue: if notification-service is down, events wait and are delivered later | `api-gateway/.../FallbackController.java`, `booking-service/.../CaretakerAvailabilityChecker.java`, `BookingService#reverifyPendingBookings`, `scripts/demo-resilience.sh` |
| **Security at the gateway** (3) | `JwtAuthenticationFilter` (GlobalFilter) validates HS256 JWT signature + expiry on every non-public route → 401 if invalid. Strips client-supplied `X-User-*` headers (anti-spoofing) and forwards verified `X-User-Id / X-User-Role`. Passwords are BCrypt-hashed, and role-based check (ADMIN) is used for caretaker management | `api-gateway/.../security/JwtAuthenticationFilter.java` |

---

## 3. Running on Minikube

### Prerequisites
```bash
brew install minikube          # kubectl, Docker Desktop, JDK 17 and Maven are also needed
open -a Docker                 # Docker Desktop must be running
```

### Steps
```bash
./scripts/minikube-start.sh    # minikube start --container-runtime=docker --cpus=4 --memory=6144
./scripts/build-images.sh      # mvn package (runs tests) + docker build inside minikube
./scripts/deploy.sh            # kubectl apply -f k8s/ and wait for all pods (≈3–5 min first time)

# in a separate terminal (keep it open) - opens the web app, Eureka and RabbitMQ, auto-reconnects:
./scripts/port-forward.sh
```
Open **http://localhost:8080** for the web UI, or use the demo scripts:
```bash
./scripts/demo-flow.sh         # security → login → pet → booking (sync) → double-booking/ownership rules → notifications (async) → complete + review → rating update (async #2)
./scripts/demo-resilience.sh   # kills caretaker-service, then notification-service, and shows the system still answering
```

Useful dashboards (opened by `port-forward.sh`):
- Eureka → http://localhost:8761
- RabbitMQ → http://localhost:15672 (petcare / petcare123)
- `kubectl get pods -n petcare -o wide`

Clean up: `./scripts/cleanup.sh` (removes the app, **keeps** database data, which shows persistence) · `./scripts/cleanup.sh --wipe-data` (also erases the data, so the next deploy starts fresh) · `minikube stop` (pauses the cluster) · `minikube delete` (removes it)

> **Tips:** If you just restarted or redeployed a service, wait about 30 s before demoing, because Eureka and the gateway need that long to forget the old pod.
> `port-forward.sh` reconnects by itself if a pod restarts; a plain `kubectl port-forward` would stop.
> Docker Desktop must be running before `minikube start`.
> The cluster must use the Docker runtime (the start script sets this), otherwise `minikube docker-env` will not work.

### Run locally without Kubernetes (development)
Every service defaults to an in-memory H2 database, so you can run the jars directly (start discovery first). For async events, start RabbitMQ with `docker run -d -p 5672:5672 rabbitmq:3.13-alpine`.
```bash
mvn clean package
java -jar discovery-service/target/discovery-service.jar &
for s in user-service caretaker-service booking-service notification-service api-gateway; do java -jar $s/target/$s.jar & done
```

### Tests
```bash
mvn test        # 74 tests across all modules
```

---

## 4. Live demo script (for evaluation)

1. **Deployment.** `kubectl get pods,svc -n petcare` shows 11 pods (6 apps + 4 PostgreSQL + RabbitMQ). Open the Eureka dashboard and show all services registered.
2. **Database per service.** `kubectl get deploy -n petcare -l tier=database` shows 4 databases. Optionally:
   `kubectl exec -n petcare deploy/booking-db -- psql -U petcare -d booking_db -c "select id,status,total_price from bookings;"`
3. **Security.** `curl -i localhost:8080/api/bookings` returns **401 from the gateway**. Log in to get a token, and the same call returns 200.
4. **Sync call.** Create a booking. The response includes `caretakerName` and `totalPrice`, which booking-service got synchronously from caretaker-service.
5. **Async event.** Open the notifications. The message was created by notification-service from the RabbitMQ event. Show the queue in the RabbitMQ UI.
6. **Resilience.**
   ```bash
   kubectl scale deploy caretaker-service -n petcare --replicas=0
   ```
   - `/api/caretakers` → **503 fallback JSON from gateway**
   - `/api/pets`, `/api/bookings`, `/api/notifications` → still **200**
   - new booking → **202 PENDING_VERIFICATION** (circuit-breaker fallback)
   - `kubectl scale ... --replicas=1` → the booking turns **CONFIRMED** within ~20 s and a "Good news!" notification appears.

   You can also do the same with `notification-service`. Bookings keep working and the queued notifications arrive once it is back.
   (`./scripts/demo-resilience.sh` automates all of this.)

---

## 5. API reference (all via gateway `http://localhost:8080`)

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/register` | public | `{name,email,password,phone}` |
| POST | `/api/auth/login` | public | `{email,password}` → `{token,...}` |
| GET | `/api/users/me` | JWT | current user |
| POST/GET | `/api/pets` | JWT | add / list my pets |
| GET/PUT/DELETE | `/api/pets/{id}` | JWT | manage a pet |
| GET | `/api/caretakers?serviceType=&city=&onlyAvailable=` | JWT | search caretakers |
| GET | `/api/caretakers/{id}/availability` | JWT | availability + price (also used internally by booking-service) |
| POST | `/api/caretakers` | JWT **ADMIN** | add caretaker |
| PUT | `/api/caretakers/{id}` | JWT **ADMIN** | edit profile (rating is not editable, only reviews change it) |
| PATCH | `/api/caretakers/{id}/availability?available=false` | JWT **ADMIN** | pause / resume bookings |
| DELETE | `/api/caretakers/{id}` | JWT **ADMIN** | remove caretaker |
| GET | `/api/users` | JWT **ADMIN** | all users with their pet counts |
| POST | `/api/bookings` | JWT | `{petId,caretakerId,startTime,hours,notes}` → 201 CONFIRMED / 202 PENDING / 400 not your pet / 409 caretaker busy or slot already booked |
| GET | `/api/bookings`, `/api/bookings/{id}` | JWT | my bookings |
| PATCH | `/api/bookings/{id}/cancel` | JWT | cancel (emits event) |
| PATCH | `/api/bookings/{id}/complete` | JWT | mark a CONFIRMED booking as done (emits event) |
| POST | `/api/bookings/{id}/review` | JWT | `{rating 1-5, comment}` on a COMPLETED booking, once (emits event → caretaker rating updated) |
| GET | `/api/bookings/reviews/caretaker/{caretakerId}` | JWT | reviews of a caretaker |
| GET | `/api/bookings/admin` | JWT **ADMIN** | every booking on the platform |
| PATCH | `/api/bookings/admin/{id}/cancel` | JWT **ADMIN** | cancel any booking (owner gets notified via the event) |
| GET | `/api/notifications?unreadOnly=` | JWT | my notifications |
| PATCH | `/api/notifications/{id}/read` | JWT | mark read |

Seeded data: admin user **admin@petcare.com / admin123** and 5 sample caretakers (with ratings and review counts).

### Web UI features (http://localhost:8080)
Single page served by the gateway; it only calls `/api/**` through the gateway. **Light and dark theme** (follows the system setting, toggle in the top bar, remembered), works on phones.

**Pet owner**
- **Find care**: caretaker cards with rating, reviews dialog, search, service-type chips and an "available only" switch; **Book** opens a dialog with a live price estimate
- **My pets**: add (dialog) / remove
- **Bookings**: Upcoming / To review / Past tabs, **Mark completed**, **Cancel**, clickable ★ rating + comment
- 🔔 Notification bell with unread count (click one or "mark all read")
- If caretaker-service is down the last caretaker list stays visible with a warning, and bookings are accepted as *pending*

**Admin** (separate console, no owner pages)
- **Overview**: total bookings, earned revenue, pending verifications, caretakers, owners, average review; bookings-by-status bar; latest bookings; most-booked caretakers; live service health
- **Bookings**: every booking with owner names, status filter, search and **admin cancel**
- **Caretakers**: table with bookings and earnings per caretaker, **add / edit** dialog, *accepting bookings* switch, remove
- **Users**: all accounts with pets, bookings and amount spent

Both roles: top-bar **system status** (turns red and names the service that is down), auto-refresh every 15 s.

### Booking status lifecycle
```
            pet not owned by caller          ──► 400 (not stored)
            slot overlaps an active booking  ──► 409 (not stored)
 POST ──┤   caretaker-service UP & busy      ──► 409 (not stored)
            caretaker-service UP & available ──► CONFIRMED ──► COMPLETED ──► review (1-5 ★) ──► caretaker rating updated (async)
            caretaker-service DOWN           ──► PENDING_VERIFICATION ──(auto re-check every 20s)──► CONFIRMED / REJECTED
            CONFIRMED / PENDING_VERIFICATION ──► CANCELLED
```

---

## 6. Design notes and possible extensions
- Services share **no code**. The event contract (`BookingEvent`) is duplicated in producer and consumer, so they are coupled only through the JSON format.
- If RabbitMQ itself is down, bookings still succeed and the publish error is logged. A **transactional outbox** would guarantee delivery even then.
- Production hardening: a secret manager instead of a plain Secret, HPA autoscaling, Flyway migrations instead of `ddl-auto=update`, and distributed tracing.
