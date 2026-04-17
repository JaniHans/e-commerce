# I Love Shopping

`i-love-shopping` is a backend-first B2C e-commerce project. It is being built in stages, starting with the core system: authentication, database design, product catalog structure, carts, orders, payments, and the supporting domain model needed for a larger storefront later.

## Prerequisites

- Java 21
- Docker Desktop or Docker Engine with Docker Compose
- PowerShell on Windows or a compatible shell
- A PostgreSQL instance if you do not want to run the database through Docker
- Google OAuth credentials

The project includes the Maven Wrapper, so a separate Maven installation is not required.

## Tech Stack

- Java 21
- Spring Boot 4
- Spring Security
- OAuth2 Client / Resource Server support
- Spring Data JPA
- Flyway
- PostgreSQL
- Docker Compose
- Lombok

## Local Setup

Recommended development flow: run PostgreSQL in Docker and run the backend locally.

### 1. Create local environment configuration

```powershell
cp .env.example .env
```

Then update `.env`:

- add the values required for your local setup
- if you will run the backend locally instead of in Docker, adjust the datasource host accordingly

### 2. Start PostgreSQL and Backend

```powershell
docker compose up --build
```
The backend runs on `http://localhost:8080`.

## How To Run Tests

PowerShell:

```powershell
cd backend
.\mvnw.cmd test
```

## API Documentation

TBD.

## Deployment

TBD.
