# Local accounts

The app supports self-registration with a username and password. Usernames are case-insensitive, 3-32 characters, and may contain letters, numbers, `.`, `_`, and `-`. Passwords must be at least 8 characters and at most 72 UTF-8 bytes. Passwords are stored as BCrypt hashes in `data/users.json`; the file is created on first registration and is ignored by Git.

Set a JWT signing secret of at least 32 UTF-8 bytes before starting the app. For PowerShell, generate one with OpenSSL and set it for the current terminal:

```powershell
$env:APP_AUTH_JWT_SECRET = (openssl rand -base64 32).Trim()
mvn spring-boot:run
```

The secret can instead be set in the environment used to launch the packaged JAR. The app intentionally fails to start when the secret is missing or too short. `APP_AUTH_USERS_FILE` can override the default user database path.

Registration and login are available at `POST /api/auth/register` and `POST /api/auth/login` with JSON fields `username` and `password`. Both return a one-hour JWT access token. Send it as `Authorization: Bearer <token>` to protected `/api/**` endpoints. The static UI stores the token in browser `localStorage`; logging out removes it. `GET /api/health`, auth endpoints, and static assets remain public.

Chat context is isolated per username in memory and is lost when the app restarts. This JSON store is intended for a single local app instance and a small set of trusted users, not internet-facing deployment. Because browser localStorage is accessible to page JavaScript, do not host the app or browse untrusted content on the same origin.
