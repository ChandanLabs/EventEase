# EventEase

EventEase is a full-stack event booking platform with a Spring Boot backend, React frontend, and an AI assistant for event discovery and booking-related queries.

## Architecture & Tech Stack

### Backend
- **Java 21 & Spring Boot 3**
- **Spring Security & JWT** for authentication and role-based access control (RBAC).
- **MySQL & Spring Data JPA** for persistence.
- **Event Service**: separately runnable Spring Boot application on port 8082 that owns event and ticket catalog writes.
- **Redis** for caching.
- **Kafka** for event-driven notifications and asynchronous processing.
- **Bucket4j** for API rate limiting.
- **Resilience4j** for circuit breaker and retry mechanisms.
- **Spring AI** for the EventEase assistant.
- **Actuator & Prometheus** for observability and monitoring.
- **Swagger/OpenAPI** for API documentation.

### Frontend
- **React 19 & React Router**
- **Vite**
- **Tailwind CSS v4**
- **Axios**
- **Lucide React**

## Backend Performance Optimizations

The project includes several code-level data-access optimizations. These changes target avoidable database work and unnecessary application-side processing. They have been implemented and covered by focused tests; performance percentages are intentionally not claimed because representative before-and-after load-test measurements have not yet been collected.

### 1. Event search: reduce N+1 queries
- Applied Spring Data JPA `@EntityGraph(attributePaths = "venue")` to the paginated event-search repository method.
- Fetches the required to-one `venue` association with the event page instead of triggering a separate lazy-load query for each event.
- Keeps the API response shape and pagination behavior unchanged.

### 2. Hibernate batch fetching
- Configured `spring.jpa.properties.hibernate.default_batch_fetch_size: 32`.
- Allows Hibernate to initialize eligible lazy associations in batches, reducing repeated database round trips.
- Relationships remain lazy; this does not make every association eager.

### 3. AI knowledge retrieval: filter in the database
- Added a repository finder, `findByEmbeddingProfile`, for the active embedding profile.
- Retrieval now asks the database for matching knowledge chunks rather than loading every profile and filtering the full collection in application code.
- Retains the exact Java-side profile check to preserve the previous case-sensitive matching behavior.

### Existing booking safeguards
- Booking creation and cancellation use transactional boundaries.
- Ticket inventory reservation uses a guarded atomic database update to prevent overselling.
- Request-key idempotency prevents duplicate booking processing.
- Kafka booking events are published asynchronously without waiting for the send future in the request flow.

### How to validate performance
For meaningful before-and-after comparisons, use representative data and the same request workload. Compare:
- SQL statement/query counts for paginated event search and booking history.
- Response-time percentiles (p50/p95), throughput, and error rate under load.
- Rows returned and retrieval time for AI knowledge searches with multiple embedding profiles.

Do not interpret the optimizations above as measured percentage gains until those benchmarks have been run.

## Getting Started

### Prerequisites
- Java 21
- Node.js 18+
- Docker and Docker Compose
- Maven

### Environment Variables

Before starting the backend, copy `.env.example` to `.env` for Docker Compose, or export the variables in your shell. The following values are required or commonly customized:
- `OPENAI_API_KEY`: Optional for the core booking flow; required for the AI assistant.
- `AI_ENABLED`: Set to `true` together with `OPENAI_API_KEY` to enable the AI assistant (defaults to `false`).
- `JWT_SECRET`: Secret key for signing JWTs (required; use a unique value of at least 32 bytes).
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: MySQL connection details.
- `REDIS_HOST`, `REDIS_PORT`: Redis connection details.
- `KAFKA_BOOTSTRAP_SERVERS`: Kafka broker details.

### Running with Docker Compose

Start the Dockerized backend and required infrastructure (MySQL, Redis, Kafka, Zookeeper, and the Event Service):

```bash
docker-compose up -d
```

The main application starts first and creates/backfills the booking-owned `ticket_inventory` table. The Event Service then starts against the same MySQL database. Existing `events`, `ticket_types`, and booking rows are retained; the old `ticket_types.available_quantity` column is preserved but no longer used as a live balance. The Event Service is the only service that writes event/ticket metadata. The main application is the only service that changes reservation counts.

### Backend Setup

Maven does not load `.env` automatically. In each PowerShell terminal used to start a service, import the existing local `.env` into that process (values are not echoed):

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim().Trim('"').Trim("'"), 'Process')
  }
}
```

Confirm `DB_NAME` and the database portion of `DB_URL` against the existing schema with an authorized database administrator before connecting. Both local applications default to `127.0.0.1:3306`; set the shared `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` in `.env`. Do not use a MySQL root account for application access.

1. Open a terminal in the root directory and import `.env` as shown above.
2. Run the main Spring Boot application:

   ```bash
   mvn spring-boot:run
   ```
3. The backend starts on `http://localhost:8080` in local Maven mode. Docker Compose exposes it at `http://localhost:8081`.
4. Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### Running the Event Service locally

The Event Service is an independent Spring Boot process, not a separate database. It requires the same verified MySQL schema and shared JWT signing secret. In a second terminal, import the same `.env` values, start the main backend first so its idempotent initializer can prepare `ticket_inventory`, and then run:

```powershell
mvn -f event-service\pom.xml spring-boot:run
```

It listens at `http://localhost:8082`. Event and ticket endpoints keep their existing `/api/v1` paths and JSON formats. Public event/ticket reads and administrator-only catalog writes are protected by the same JWT claims and signing secret as the main backend.

### Frontend Setup

1. Navigate to the frontend directory:

   ```bash
   cd frontend
   ```
2. Install dependencies:

   ```bash
   npm install
   ```
3. Start the development server:

   ```bash
   npm run dev
   ```
4. The React application is available at `http://localhost:5173`. During Vite development, the main backend defaults to `http://localhost:8080`; production builds retain `http://localhost:8081` for the Compose host mapping. Event and ticket calls use `VITE_EVENT_API_BASE_URL` (default `http://localhost:8082`). If overriding either URL, set `VITE_API_BASE_URL` or `VITE_EVENT_API_BASE_URL` in the frontend process environment before starting Vite.

## AI Assistant Setup

The EventEase Assistant is powered by Spring AI and uses context-aware tool calling to fetch live data from the backend.

1. Set `AI_ENABLED=true` and export `OPENAI_API_KEY` before running the backend.
   - PowerShell: `$env:OPENAI_API_KEY="your-key"`
   - Bash: `export OPENAI_API_KEY="your-key"`
2. The assistant widget is accessible from the frontend once logged in.
3. It can search for events, check ticket availability, and query authenticated booking history.

## Free self-hosted deployment

The frontend alone can be hosted on a static site provider, but bookings and event data require the backend services and database. One possible $0 hosting route for the complete app is an Oracle Cloud Always Free Ampere VM, subject to account eligibility and capacity, plus a free DuckDNS hostname. Free-tier availability and terms can change; account verification may be required. The app's AI assistant is disabled by default, and payment handling is currently mocked.

The production Compose overlay serves the frontend and APIs through Caddy, which obtains HTTPS certificates automatically. Only ports 80 and 443 are published; MySQL, Redis, Kafka, and the application containers remain private to the Compose network.

Push these deployment changes to your Git remote before cloning the project onto the VM. Install Docker Compose plugin 2.24 or newer because the production overlay uses the `!reset` merge tag.

1. Create an eligible Always Free Ampere VM and install Docker Engine with the Compose plugin.
2. Assign the VM a public IP. Create a free DuckDNS hostname pointing to that IP, then allow inbound TCP ports 80 and 443 in both the cloud firewall/security list and the VM firewall. Keep SSH restricted to your own IP.
3. Clone this repository onto the VM, then create a private environment file:

   ```bash
   cp .env.example .env
   nano .env
   ```

   Set `DB_PASSWORD` to a new strong password, `JWT_SECRET` to a unique random secret of at least 32 bytes, `ADMIN_INITIAL_PASSWORD` to a strong one-time password for the initial `admin@eventease.com` account, and `DOMAIN` to your DuckDNS hostname. Do not commit or share `.env`. Leave `AI_ENABLED=false` unless you have configured a paid OpenAI API key.
4. Start the production stack:

   ```bash
   docker compose -f docker-compose.yml -f docker-compose.production.yml up --build -d
   ```

5. After the first successful backend startup, remove `ADMIN_INITIAL_PASSWORD` from `.env` and recreate the backend container so the secret is no longer retained in its container environment. The admin account remains in the database:

   ```bash
   docker compose -f docker-compose.yml -f docker-compose.production.yml up -d --force-recreate eventease-app
   ```

   Wait for the services to become healthy, then open `https://YOUR-HOSTNAME`. Check startup with:

   ```bash
   docker compose -f docker-compose.yml -f docker-compose.production.yml ps
   docker compose -f docker-compose.yml -f docker-compose.production.yml logs -f caddy
   ```

Use an ARM-capable VM image and confirm the free-tier quota before provisioning. A VM is self-managed: update the OS and images, keep backups, and monitor available disk and memory. For a public production service, replace the development-oriented database defaults and review the application's security and payment configuration before accepting real users.

## Screenshots

_Add current screenshots of the customer experience and admin dashboard here._

## Testing

- **Backend tests:** `mvn test` in the root directory.
- **Event Service tests:** `mvn -f event-service\pom.xml test`.
- **Frontend build:** `npm run build` inside `/frontend`.
