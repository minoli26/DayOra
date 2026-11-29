# API standards (E00-06)

## Basics

- REST + JSON under `/api`. OpenAPI spec at `/v3/api-docs`, Swagger UI at `/swagger-ui.html` (dev profile only).
- Authentication: `Authorization: Bearer <access token>`. Public endpoints: `/api/health`, `/api/auth/**`.
- Every endpoint works only on the logged-in user's data. A resource that belongs to someone else returns
  **404**, not 403, so ids cannot be probed.
- Dates are ISO-8601: `2026-11-28` for dates, `2026-11-28T06:30:00Z` for instants. Money is a JSON number with 2
  decimals in LKR.

## Status codes

| Code | When |
|------|------|
| 200 / 201 / 204 | OK / created / no body |
| 400 | Validation or business rule failed |
| 401 | Missing or invalid token |
| 403 | Logged in but not allowed (e.g. admin endpoints) |
| 404 | Not found or not yours |
| 409 | Conflict (duplicate email, active budget exists, category in use...) |
| 500 | Unexpected error - details are logged, never returned |

## Error body

Every error, including security errors, uses the same shape (`ApiError`):

```json
{
  "code": "VALIDATION_FAILED",
  "message": "Some fields are invalid",
  "status": 400,
  "path": "/api/transactions",
  "timestamp": "2026-11-28T06:30:00Z",
  "fieldErrors": [{ "field": "amount", "message": "must be greater than 0" }]
}
```

`code` is stable and machine-readable (the frontend switches on it); `message` is safe to show to the user.

## Validation

Request DTOs are Java records with Bean Validation annotations (`@NotBlank`, `@Email`, `@DecimalMin`,
`@Digits`, ...) and controllers use `@Valid`. Business rules that need the database (e.g. "a category with
sub-categories needs a sub-category") throw `BadRequestException` / `ConflictException` with a specific code.

## Pagination

List endpoints that can grow take `page` (0-based) and `size` (max 100) and return:

```json
{ "items": [], "page": 0, "size": 30, "totalItems": 120, "totalPages": 4 }
```

## Files

Uploads never go through the API. The client asks for a presigned URL (`POST .../upload-url`), PUTs the file
straight to S3 / SeaweedFS, then saves the returned `key` (`PUT .../receipt`). Keys are always under
`users/<userId>/`; size and type limits are checked before signing.
