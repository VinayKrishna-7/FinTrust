# FinTrust

A full-stack banking and financial transaction management application built with **Java 17**, **Spring Boot 3**, **Spring Security (JWT)**, **MySQL 8**, **Redis**, **Kafka**, and **React**.

## Features

- Customer registration, JWT login, and profile management
- Savings and Current bank accounts with status management (`ACTIVE`, `FROZEN`, `CLOSED`)
- Deposits, withdrawals, and atomic fund transfers with idempotency keys
- Transaction history and downloadable PDF account statements
- Transaction notifications and audit logging
- Admin and Bank Employee dashboard
- Light and dark mode UI

## Tech Stack

- **Backend**: Java 17, Spring Boot 3, Spring Data JPA, Spring Security, JWT, OpenPDF, Swagger
- **Frontend**: React 18, Vite, Axios, React Router
- **Infrastructure**: MySQL 8, Redis, Apache Kafka, Docker Compose (H2 local profile included)

## Running Locally

### Option 1: Docker Compose

```bash
docker compose up --build
```

- Frontend: http://localhost:3000
- Backend API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

### Option 2: Standalone Local Development

**Backend (H2 local profile):**

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

**Frontend:**

```bash
cd frontend
npm install
npm run dev
```

- Frontend: http://localhost:5173

## Demo Accounts

| Role | Username | Password |
| --- | --- | --- |
| Customer | `alice` | `Alice@123` |
| Customer | `bob` | `Bob@123` |
| Bank Employee | `employee` | `Employee@123` |
| Admin | `admin` | `Admin@123` |
