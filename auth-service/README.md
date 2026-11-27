# Auth Service

Authentication microservice with registration, login, BCrypt password hashing and JWT tokens.

## Endpoints

```text
POST /api/auth/register
POST /api/auth/login
```

The service uses the `location_auth` MySQL database by default. Configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `JWT_SECRET` through environment variables for local or production environments.
