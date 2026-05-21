Status: ready-for-agent

# Attachments (local disk storage)

## What to build

File attachments on Tickets stored on local disk under `./uploads/`.

- `Attachment` entity: filename, contentType, filePath, ticketId
- `POST /tickets/:ticketId/attachments` — multipart `file`; max 10 MB; allowed types: image/png, image/jpeg, application/pdf, text/plain
- `DELETE /tickets/:ticketId/attachments/:attachmentId` — remove DB record and disk file
- Reject oversize and disallowed content types with appropriate ErrorResponse
- AuditLog on attachment CREATE/DELETE
- Tests: upload success, type rejection, size rejection, delete removes file

## Acceptance criteria

- [ ] Upload returns metadata per README (no file bytes in DB)
- [ ] Invalid type or >10 MB rejected
- [ ] Delete removes attachment from disk and DB
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
