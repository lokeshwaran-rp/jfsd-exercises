# Verification status

Verified on 2026-12-11 with JDK 21, Maven 3.9 and MongoDB (local):

- `mvn clean package` compiles with no errors.
- The application starts and connects to MongoDB; Swagger UI loads.
- Sample data imports cleanly; all seeded users log in with `Password@123` (inactive user gets 401).
- Tested over HTTP: register (201, duplicate 400, validation 400), login, 401 without credentials,
  403 for wrong role / other user's request, full lifecycle create -> update -> submit -> assign -> approve -> close -> archive,
  soft delete (then 404), user activation, enum and JSON errors (400).
- MongoDB contains only the `users` and `requests` collections after testing; new requests store user ids as ObjectId.
- Cookie variant: `GET /api/auth/csrf` sets `XSRF-TOKEN`; login without the CSRF header returns 403; login sets the
  `accessToken` cookie with `HttpOnly; SameSite=Lax`; POST without or with a wrong `X-XSRF-TOKEN` returns 403;
  logout clears the cookie and the next request returns 401; the Swagger UI page sets the XSRF-TOKEN cookie.
- Browser-style test: the XSRF-TOKEN cookie survives authenticated GETs and repeated POSTs succeed (`NullAuthenticatedSessionStrategy`).
- Every error returns the same `ApiErrorResponse` JSON, including errors raised in the security filter chain (401 not logged in; 403 wrong role / bad CSRF token).
