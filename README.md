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
Push-Location backend
.\mvnw.cmd test
Pop-Location
```

## API Documentation

TBD.

## Deployment

TBD.

## Setting up 2FA with POSTMAN 
- use a normal login endpoint to receive JWT
- perform POST request on /totp/setup, receive secret to set up your account with the site in google authenticator app
- /totp/confirm and receive recovery codes

## Logging in with 2FA with POSTMAN
- use a normal login endpoint again and mark down the challenge id
- call /auth/2fa/verify with {challengeId: from the login response, code : googleauthenticator onetime passwod}
- receiving once again an authenticated session