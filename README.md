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
cp .env.example backend/.env
```

- `.env` (repo root) is read by Docker Compose.
- `backend/.env` is read when you run the backend from `backend` with Maven.
- Keep the same secret values in both files. The datasource host is the exception: Docker uses the `postgres` service host; local Maven uses `localhost`.

Leave the rest of `.env.example` as-is. Configure only these secrets:

**Google OAuth** — create an OAuth 2.0 Web client in [Google Cloud Credentials](https://console.cloud.google.com/apis/credentials):

- `GOOGLE_CLIENT_ID`
- `GOOGLE_CLIENT_SECRET`

**reCAPTCHA v3** — create a site in [reCAPTCHA Admin](https://www.google.com/recaptcha/admin):

- `CAPTCHA_SECRET` (server secret)
- `VITE_RECAPTCHA_SITE_KEY` (frontend site key) in frontend folder .env.local

**JWT and 2FA encryption** — generate two independent base64 secrets (32 bytes each):

- `JWT_ACCESS_SECRET`
- `TWO_FACTOR_ENCRYPTION_KEY`

```powershell
openssl rand -base64 32
```

```powershell
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

**Gmail SMTP** (only when testing real email delivery) — use a [Google App Password](https://myaccount.google.com/apppasswords), not your account password. SMTP settings: [Gmail SMTP](https://support.google.com/mail/answer/7126229).

- `SPRING_MAIL_USERNAME`
- `SPRING_MAIL_PASSWORD`

### 2. Start PostgreSQL and Backend

Running backend in local development: start only PostgreSQL in Docker, then run the backend from `backend` so it reads `backend/.env`.

```powershell
docker compose up -d postgres
cd backend
.\mvnw.cmd spring-boot:run
cd ..
```

Full Docker flow: run PostgreSQL and the backend in Docker. This uses the root `.env`.

```powershell
docker compose up --build
```

## How To Run Tests

PowerShell:

```powershell
cd backend
.\mvnw.cmd test
cd ..
```

## API Documentation

OpenAPI specification: [docs/api/openapi.yaml](docs/api/openapi.yaml).

## Deployment

TBD.

