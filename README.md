<p align="right">
  <img src="https://img.shields.io/badge/EN-active-0A66C2?style=flat-square" height="20" alt="English" />
  <a href="./README.tr.md"><img src="https://img.shields.io/badge/TR-T%C3%BCrk%C3%A7e-555555?style=flat-square" height="20" alt="Türkçe" /></a>
</p>

# Barber Reservation

An end-to-end barbershop appointment management system supporting multi-tenancy (multiple shops) and multiple staff members (barbers). Customers can book an appointment by selecting a barber and an available time slot from a shop-specific link (`/:slug`), or cancel their appointment using a cancellation code; barbers manage their daily timeline, monthly calendar, working hours, staff, blacklist, and shop settings from the admin panel (`/:slug/admin`).

The backend is built as a Java 21 + Spring Boot 4.1.1 REST API, and the frontend is built as a React 19 + TypeScript + Vite + Tailwind CSS v4 single-page application (SPA).

## Features

**Customer side**
- Shop-specific URL (`/:slug`), shop-specific cover image, and dynamic page title
- Root route (`/`) redirects to the corresponding shop if `VITE_DEFAULT_SHOP_SLUG` is defined, or displays a landing screen otherwise
- Active staff (barber) selection (via `PublicBarberResponse`; barber phone numbers are not exposed to customers) and listing of available slots for the selected date
- Appointment booking with service selection and one-click cancellation via the generated PNR / cancellation code
- Mobile-friendly (responsive) UI
- Appointment confirmation and automated reminder messages via Twilio WhatsApp API

**Barber / admin side (`/:slug/admin`)**
- JWT-based login, `/auth/me` profile verification, and automatic redirect to the shop's customer page on an invalid session (401)
- **Daily Timeline:** Date (`Dün`, `Bugün`, `Yarın` and weekday display) and staff filtering, summary cards (`Onaylı Randevular`, `Boş Slotlar`, `İptal`), appointment status updates (`CONFIRMED`, `CANCELLED`, `COMPLETED`), and blacklisting customers
- **Calendar:** Monthly appointment and slot summary by date range, plus day-detail view
- **Working Hours (Slot Management):** Single slot creation, daily bulk slot generation for a single barber (`/admin/generate`), one-click bulk slot generation across a date range for all active barbers (`/admin/generate-all`), individual slot deletion (safe deactivation if linked to an appointment), and closing a day by clearing empty slots
- **Staff (Barber Management):** Adding, editing, activating/deactivating barbers, configuring default working hours / slot duration / weekly day off and date-range leave (controlled cancellation for conflicting future appointments), and deletion (soft-delete by cancelling future active appointments)
- **Blacklist:** Adding customers to the blacklist using normalized Turkish mobile phone formatting, listing entries, and removing blocks
- **Settings:** Updating shop name, phone, address, shop open/closed status, and admin username / password (issues a new JWT)

**Platform management (Multi-shop / Onboarding)**
- Creating a new shop + admin + initial barber and setting a shop-specific cover image (`coverImageUrl`) via platform endpoints protected with the `X-Platform-Key` header (shop admins cannot change the cover image)

**Scheduled tasks (`Europe/Istanbul`)**
- Every day at `03:00`, past and unbooked slots are cleaned up (`TimeSlotCleanupTask`).
- Every day at `19:00`, reminders are sent for the next day's appointments (`WhatsAppReminderScheduler`).
- Tasks running every 5 minutes send reminders to customers 2 hours and 30 minutes before their appointment; each reminder is tracked with a separate flag to prevent duplicate sends.

## Technologies

| Layer | Technologies |
| :--- | :--- |
| Backend | Java 21, Spring Boot 4.1.1, Spring Web, Spring Data JPA (Hibernate), Spring Security, Bean Validation |
| Authentication & Security | JWT (`jjwt 0.12.6`), BCrypt, `X-Platform-Key` API key, IP-based Rate Limiting |
| Database | PostgreSQL |
| Documentation | `springdoc-openapi` 3.1.1 (Swagger UI) |
| Notifications | Twilio WhatsApp API |
| Frontend | React 19, TypeScript, Vite 8, React Router 7, Axios, Tailwind CSS v4 |
| Tools | Maven Wrapper (`mvnw`), Docker (for PostgreSQL), Git |

## Data Model

- **Shop**: Shop name, unique `slug`, phone, address, `coverImageUrl`, and `isActive` status
- **Admin**: Admin account linked to a shop (with BCrypt-hashed password)
- **Barber**: Staff member/barber linked to a shop; specialty, phone, default start/end time, slot duration, weekly day off (`dayOff`), date-range leave (`leaveStartDate`/`leaveEndDate`), `active`, and `deleted` fields
- **TimeSlot**: Date, start time, and end time linked to a shop and barber; `booked` and `active` fields. Includes a unique constraint on `(barber_id, slot_date, start_time)` and indexes on `(shop_id, slot_date)` and `(barber_id, slot_date)`.
- **Appointment**: Customer name, normalized phone number, service type, status (`CONFIRMED`, `CANCELLED`, `COMPLETED`), unique cancellation code, and reminder flags linked to a shop, barber, and slot
- **Blacklist**: Customer phone numbers blocked per shop (`(shop_id, customer_phone)` unique constraint), block reason, and date

## API Overview

All endpoints are under `/api/v1`. Full details can be inspected via Swagger UI, which is enabled in the `dev` profile.

| Domain | Method and Path | Access |
| :--- | :--- | :--- |
| System health | `GET /health` | Public (`SELECT 1` DB check) |
| Authentication | `POST /auth/login` | Public |
| Session profile | `GET /auth/me` | JWT required |
| Shop info | `GET /shops/slug/{slug}`, `GET /shops/{shopId}/barbers` | Public |
| Available slots | `GET /slots/available` | Public |
| Booking / cancellation | `POST /appointments`, `DELETE /appointments/cancel/{cancellationCode}` | Public |
| Shop management | `PUT /shops/{shopId}`, `PATCH /shops/{shopId}/status` | JWT required |
| Appointment management | `GET /admin/appointments`, `GET /admin/appointments/range`, `PATCH /admin/appointments/{id}/status` | JWT required |
| Slot management | `GET /admin/slots`, `POST /admin/slots`, `POST /admin/generate`, `POST /admin/generate-all`, `DELETE /admin/slots/{id}`, `DELETE /admin/slots/by-date/{shopId}/{date}` | JWT required |
| Staff management | `GET /admin/barbers`, `POST /admin/barbers`, `PUT /admin/barbers/{barberId}`, `PATCH /admin/barbers/{barberId}/status`, `PUT /admin/barbers/{barberId}/schedule`, `DELETE /admin/barbers/{barberId}` | JWT required |
| Blacklist | `GET /admin/blacklist`, `POST /admin/ban-customer`, `DELETE /admin/blacklist/{id}` | JWT required |
| Admin security | `PUT /admin/{adminId}/security` | JWT required |
| Platform management | `POST /platform/shops`, `PATCH /platform/shops/{shopId}/cover-image` | `X-Platform-Key` required |

## Setup and Running

### Prerequisites
- Java 21
- Node.js (current LTS) and npm
- Docker (to quickly spin up PostgreSQL) or a local PostgreSQL instance
- Optional: Twilio account for WhatsApp notifications

### 1. Database

The default configuration expects the `barberdb` database on `localhost:5433` (the local `dev` profile uses `barberpassword` as the default password):

```bash
docker run --name barber-postgres \
  -e POSTGRES_DB=barberdb \
  -e POSTGRES_USER=barberuser \
  -e POSTGRES_PASSWORD=barberpassword \
  -p 5433:5432 \
  -d postgres
```

### 2. Backend profiles and environment variables

The base `application.properties` file ships with production-safe (fail-safe) defaults (`spring.jpa.hibernate.ddl-auto=validate`, Swagger disabled, initial seeding disabled, and no default active profile assigned).

- **Development profile (`dev`):** Use `SPRING_PROFILES_ACTIVE=dev` for local development (`ddl-auto=update`, Swagger UI enabled, initial data seed enabled, with default local development database password, JWT secret key, and platform API key configured).
- **Production profile (`prod`):** Run with `SPRING_PROFILES_ACTIVE=prod` and define the following environment variables:

| Variable | Description |
| :--- | :--- |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC connection URL |
| `SPRING_DATASOURCE_USERNAME` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `JWT_SECRET` | JWT signing key at least 32 bytes long |
| `PLATFORM_API_KEY` | Platform key (`X-Platform-Key`) for `/api/v1/platform/**` endpoints |
| `CORS_ALLOWED_ORIGINS` | Allowed frontend origins (comma-separated) |
| `APP_RATE_LIMIT_TRUST_PROXY` | Set to `true` to read `X-Forwarded-For` behind a reverse proxy |
| `TWILIO_ACCOUNT_SID` | Optional Twilio Account SID |
| `TWILIO_AUTH_TOKEN` | Optional Twilio Auth Token |
| `TWILIO_WHATSAPP_FROM` | Sender number (`whatsapp:+...`) |
| `TWILIO_CONTENT_SID` | Twilio-approved template Content SID |

If Twilio credentials are not configured, the application still runs; WhatsApp messages simply will not be sent and errors will be logged.

### 3. Running the Backend

**Linux / macOS:**
```bash
cd barber-backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**Windows PowerShell:**
```powershell
cd barber-backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- API: `http://localhost:8080`
- Health check: `http://localhost:8080/api/v1/health`
- Swagger UI (in `dev` profile): `http://localhost:8080/swagger-ui/index.html`

On first startup (in `dev` profile), if there are no shops in the database, a sample shop (`slug`: `Admin-Shop`), a default admin (`admin` / `12345678`), and a default barber (`Baş Berber`) are automatically created. After your first login, be sure to change the username and password from the **Settings** page in the admin panel.

### 4. Running the Frontend

```bash
cd barber-frontend
npm install
npm run dev
```

Optional frontend environment variables:
- `VITE_API_URL`: Backend API base URL (default: `http://localhost:8080/api/v1`)
- `VITE_DEFAULT_SHOP_SLUG`: If defined, `/` automatically redirects to this shop

The UI runs at `http://localhost:5173`:
- Customer page: `http://localhost:5173/Admin-Shop`
- Admin panel: `http://localhost:5173/Admin-Shop/admin`

## Security and Performance Notes

- Passwords are stored hashed with BCrypt; sessions are verified with stateless JWT, and shop-scoped authorization (`CurrentAdminService`) is enforced on all admin endpoints.
- Platform endpoints are protected via the `X-Platform-Key` header using constant-time comparison.
- IP-based rate limiting (`RateLimitFilter`): login `10/min`, appointment cancellation `10/min`, appointment creation `20/min`, platform endpoints `10/min`.
- Pessimistic locking (`PESSIMISTIC_WRITE`) is used during appointment creation, cancellation, status updates, and bulk slot generation to prevent concurrency issues and double bookings.
- Customer endpoints do not return barber phone numbers (`PublicBarberResponse`).
- All date and time calculations use the `Europe/Istanbul` time zone.

## Roadmap

- Production deployment files (`Dockerfile` / Docker Compose, SPA routing rules) and Flyway database migrations
- Expanding unit and integration tests
- Production WhatsApp Business templates and event-driven (`AFTER_COMMIT`) notification improvements
- Shop-specific logo and favicon support
