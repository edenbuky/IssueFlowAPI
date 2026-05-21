Status: ready-for-agent

# JWT authentication (login, logout, /auth/me)

## What to build

Complete JWT-based authentication with server-side token revocation.

- Spring Security filter chain: public `POST /users` and `POST /auth/login`; all other routes require valid JWT.
- Issue JWT on login via jjwt 0.12.x with claims: `sub`, `jti`, `iat`, `exp` (1-hour lifetime).
- `RevokedToken` entity + repository (`jti`, `expiresAt`); check deny-list on every authenticated request.
- `POST /auth/login` → `{ accessToken, tokenType: "Bearer", expiresIn: 3600 }`
- `POST /auth/logout` → write RevokedToken for current JWT's `jti`
- `GET /auth/me` → current user profile (no passwordHash)
- Tests: login success/failure, protected endpoint without token → 401, logout invalidates token, /auth/me returns profile.

## Acceptance criteria

- [ ] Login with valid credentials returns JWT
- [ ] Invalid credentials return 401 with ErrorResponse
- [ ] Logout adds token to deny-list; subsequent requests with that token return 401
- [ ] `/auth/me` returns authenticated user profile
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/01-foundation-and-user-registration.md`
