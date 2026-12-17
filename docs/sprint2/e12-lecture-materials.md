# E12-01 Lecture materials

Upload slides, PDFs, documents and images per module (max 25 MB). Files go straight from the browser to the
S3-compatible store through a pre-signed URL; the API only stores the key and hands out short-lived download
links. PDFs and images open in a preview; titles and descriptions can be edited.

**Table (V11):** `lecture_materials`.

**API:** `/api/modules/{id}/materials/upload-url`, `/api/modules/{id}/materials`, `/api/materials`,
`/api/materials/{id}` (edit, delete), `/api/materials/{id}/link` (download link).

**Shared change:** `StorageService` gets an overload that takes the allowed types and size limit, so materials
can accept slides and documents without changing receipt uploads.

**Tests:** `MaterialTypesTest`, `MaterialIT`, `materials.test.tsx`.
