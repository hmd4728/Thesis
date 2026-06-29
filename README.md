# AGV Warehouse Management & Simulation Platform

A web-based 3D warehouse management system (WMS) with AGV picking simulation, built as a bachelor thesis project. The platform combines warehouse configuration, inventory/order management, wave picking, pick sequencing (LKH-3), and multi-agent path finding (CA\*, CBS, EECBS) with a React + Three.js 3D visualization frontend and a Spring Boot + PostgreSQL backend.

## Project Structure

```
source-code/
├── warehouse-frontend/     # React + Three.js frontend (Vite, TypeScript)
├── warehouse-server/       # Spring Boot backend (Java 21, Maven)
└── docker-compose.yml      # PostgreSQL database service
```

### warehouse-frontend

React 19 + TypeScript SPA for 3D warehouse visualization and management UI.

| Layer | Technology |
|---|---|
| UI framework | React 19, Tailwind CSS 4 |
| 3D rendering | Three.js, React Three Fiber, Drei |
| State management | Zustand |
| Build tool | Vite 8 |
| HTTP client | Fetch API (proxied to backend) |

Key source directories:

```
src/
├── api/                 # Backend API client modules
├── algorithms/          # Client-side algorithm utilities
├── components/
│   ├── Warehouse3D/     # 3D warehouse scene (shelves, vehicles, camera)
│   ├── Simulation3D/    # AGV simulation playback
│   ├── controls/        # UI control components
│   └── panels/          # Management panels (inventory, orders, etc.)
├── store/               # Zustand state stores
├── hooks/               # Custom React hooks
├── types/               # TypeScript type definitions
├── utils/               # Shared utilities
├── config/              # App configuration
└── data/                # Static/seed data
```

### warehouse-server

Spring Boot 3.5 REST API with JWT authentication.

| Layer | Technology |
|---|---|
| Framework | Spring Boot 3.5, Spring Security |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Migrations | Liquibase |
| Auth | JWT (JJWT 0.12) |
| API docs | SpringDoc OpenAPI 3 (Swagger UI) |
| Build | Maven |
| Java | 21 |

Key source packages (`com.hmd.warehouseserver`):

```
├── algorithm/
│   ├── controller/      # Algorithm execution endpoints
│   ├── method/          # Algorithm implementations
│   │   ├── CooperativeAStar   # CA* path planner
│   │   ├── Cbs               # CBS path planner
│   │   ├── Eecbs             # EECBS path planner
│   │   ├── Lkh3Solver        # LKH-3 pick sequencing
│   │   ├── KMeans            # Cluster-based assignment
│   │   ├── Nn2Opt            # Nearest-neighbor + 2-opt
│   │   └── MapfUtils         # MAPF shared utilities
│   └── model/           # Algorithm request/response models
├── auth/                # JWT authentication & user management
├── inventory/           # Product, carton, and location management
├── order/               # Order CRUD and processing
├── vehicle/             # AGV fleet management
├── warehouse/           # Warehouse layout and block configuration
├── wave/                # Wave picking batch generation
├── plan/                # Execution plan persistence
├── scheduler/           # Background job scheduling
└── common/              # Shared entities, DTOs, utilities
```

## Prerequisites

| Dependency | Version |
|---|---|
| Java JDK | 21+ |
| Maven | 3.9+ |
| Node.js | 20+ |
| npm | 10+ |
| Docker & Docker Compose | Latest |

## Installation

### 1. Start the database

```bash
cd source-code
docker compose up -d
```

This starts PostgreSQL 16 on port `5432` with database `warehouse_db` (user: `postgres`, password: `postgres`).

### 2. Backend setup

```bash
cd warehouse-server

# Install dependencies and build
./mvnw clean install -DskipTests

# Run the server (port 8080)
./mvnw spring-boot:run
```

Liquibase migrations run automatically on startup and create/update the database schema.

Once running:
- API base URL: `http://localhost:8080/api`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI spec: `http://localhost:8080/v3/api-docs`

### 3. Frontend setup

```bash
cd warehouse-frontend

# Install dependencies
npm install

# Start dev server (port 5173, proxies /api to backend)
npm run dev
```

Open `http://localhost:5173` in a browser.

## Running the Project

### Development (recommended)

Start all three services:

```bash
# Terminal 1 — Database
cd source-code && docker compose up -d

# Terminal 2 — Backend
cd source-code/warehouse-server && ./mvnw spring-boot:run

# Terminal 3 — Frontend
cd source-code/warehouse-frontend && npm run dev
```

### Production build

```bash
# Build frontend for production
cd warehouse-frontend
npm run build          # outputs to dist/

# Build backend JAR
cd warehouse-server
./mvnw clean package -DskipTests
java -jar target/warehouse-server-0.0.1-SNAPSHOT.jar
```

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/warehouse_db` | Database JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | `postgres` | Database password |
| `APP_JWT_SECRET` | (built-in dev key) | Base64-encoded HS256 JWT signing key |
| `APP_JWT_ACCESS_TOKEN_EXPIRATION_MS` | `900000` (15 min) | Access token TTL |
| `APP_JWT_REFRESH_TOKEN_EXPIRATION_MS` | `604800000` (7 days) | Refresh token TTL |

## Tech Stack Summary

| Component | Technologies |
|---|---|
| Frontend | React 19, TypeScript, Three.js, R3F, Drei, Zustand, Tailwind CSS 4, Vite 8 |
| Backend | Spring Boot 3.5, Java 21, Spring Security, JPA/Hibernate, Liquibase |
| Database | PostgreSQL 16 |
| Algorithms | LKH-3 (TSP), CA\*, CBS, EECBS (MAPF), K-Means, NN+2-opt |
| API docs | SpringDoc OpenAPI 3 / Swagger UI |
| Auth | JWT (JJWT 0.12) |
| Infra | Docker Compose |
