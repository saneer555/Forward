# Requirements Document

## Introduction

ForwardOS is an AI-powered document orchestration platform for solo and small-team freight forwarders (1–10 users). The system reads emails, extracts structured data using AI, matches trade-lane templates, and generates compliant freight documents (Bill of Lading, Commercial Invoice, Packing List) in under 60 seconds per document.

The platform must be upgraded from its current state — which contains domain models, basic JWT security, stub workers, and a basic frontend — into a complete, production-grade, enterprise-ready system. This means replacing all simulated workers with real integrations, completing all backend APIs, hardening multi-tenancy, and delivering a professional frontend with full feature coverage.

The architecture is a 2-container system: a Spring Boot REST API + RabbitMQ message broker, backed by PostgreSQL, Backblaze B2 object storage, and optionally Redis for caching. The frontend is a React/Vite/Tailwind SPA.

---

## Glossary

- **System**: The ForwardOS platform as a whole
- **Backend**: The Spring Boot application serving REST APIs
- **Frontend**: The React/Vite/Tailwind single-page application
- **Orchestrator**: The One-Table Orchestrator pattern implemented via the `document_processing_state` table with optimistic locking
- **Pipeline**: The ordered sequence of processing steps — UPLOADED → OCR → EXTRACTION → TEMPLATE_MATCHING → DOCUMENT_GENERATION → COMPLETED
- **Worker**: A RabbitMQ-backed Spring component that performs one Pipeline step
- **Tenant**: An organization (freight forwarder company) that owns documents, users, shipments, and configuration
- **TenantContext**: Thread-local storage for the current tenant's UUID, set by the JWT filter on every request
- **Tier**: A Tenant's pricing plan: STARTER ($79/mo), GROWTH ($199/mo), or ENTERPRISE ($449+/mo)
- **Document**: A freight-related file uploaded for processing (B/L, Commercial Invoice, Packing List, etc.)
- **Shipment**: A logical grouping of Documents sharing the same trade movement
- **Template**: A JasperReports JRXML definition used to render a generated PDF for a specific lane/carrier/doc-type combination
- **ShareLink**: A time-limited, token-based public URL granting read-only access to a Shipment or Document without authentication
- **OCR_Worker**: The Worker that extracts raw text from uploaded images/PDFs using GPT-4o Vision (Starter) or Google Document AI (Growth+)
- **Extraction_Worker**: The Worker that uses GPT-4o mini with structured prompts to parse raw OCR text into freight fields
- **Template_Worker**: The Worker that selects the matching JasperReports Template from the database
- **Generation_Worker**: The Worker that renders the matched Template into a PDF and stores it in Backblaze B2
- **DLQ**: Dead Letter Queue — a RabbitMQ queue that captures messages that have exceeded max retry attempts
- **RLS**: PostgreSQL Row-Level Security policies that enforce tenant isolation at the database level
- **RBAC**: Role-Based Access Control — the four roles are ADMIN, OPERATOR, REVIEWER, and VIEWER
- **Stripe**: The payment processor used for subscription billing and webhook events
- **B2**: Backblaze B2 — the object storage service for uploaded and generated files
- **IMAP_Poller**: The scheduled service that polls tenant email inboxes for new freight document attachments
- **Analytics_Job**: The nightly scheduled task that aggregates per-tenant metrics into the `analytics_daily` table
- **Flyway**: The database migration tool that manages schema versioning
- **JWT**: JSON Web Token used for stateless authentication; carries userId, tenantId, email, and role claims
- **Actuator**: Spring Boot Actuator endpoints providing health checks and metrics
- **Confidence_Score**: A decimal (0–100) value returned by the Extraction_Worker indicating extraction reliability
- **Watermark**: A visual overlay applied to generated PDFs for STARTER-tier Tenants
- **Message_ID**: The RFC 2822 email header used for IMAP deduplication

---

## Requirements

### Requirement 1: One-Table Orchestrator — Complete Implementation

**User Story:** As a freight forwarder, I want uploaded documents to be processed automatically through all pipeline stages, so that I receive a compliant generated document within 60 seconds without manual intervention.

#### Acceptance Criteria

1. WHEN a Document is uploaded, THE Orchestrator SHALL create a `document_processing_state` row with `current_step = UPLOADED`, `status = PROCESSING`, and `version = 0`.
2. WHEN the Orchestrator creates a processing state row, THE Orchestrator SHALL publish the state ID to the `forwardos.ocr` RabbitMQ queue within 500 milliseconds.
3. WHILE a Document is in the Pipeline, THE Orchestrator SHALL enforce optimistic locking using the `@Version` column to prevent concurrent Worker corruption.
4. WHEN two Workers attempt to advance the same state row simultaneously, THE Orchestrator SHALL reject the second write with an `ObjectOptimisticLockingFailureException` and route the failed message to the DLQ.
5. WHEN a Worker advances a state to `COMPLETED`, THE Orchestrator SHALL set `status = COMPLETED` and `completed_at` to the current UTC timestamp.
6. WHEN a step transition is requested, THE Orchestrator SHALL validate the transition against the defined state machine and reject invalid transitions.
7. IF a Worker fails to process a message and the `retry_count` is below 2, THEN THE Orchestrator SHALL increment `retry_count` and `last_error_step` without changing `status` to FAILED.
8. IF a Worker fails and `retry_count` reaches 2, THEN THE Orchestrator SHALL set `current_step = FAILED`, `status = FAILED`, and route the message to the DLQ.
9. WHEN a user triggers a manual retry on a FAILED document, THE Orchestrator SHALL reset `current_step = UPLOADED` and re-publish to `forwardos.ocr`.
10. THE Orchestrator SHALL record the `error_message` field with a descriptive string on any failure.
11. WHEN a Document completes processing, THE Orchestrator SHALL store the `generated_file_url` referencing the B2-stored output PDF.

---

### Requirement 2: OCR Worker — Real Implementation

**User Story:** As a freight forwarder, I want messy scanned freight documents to be accurately converted to text, so that downstream extraction can parse the fields correctly.

#### Acceptance Criteria

1. WHEN the OCR_Worker receives a state ID from `forwardos.ocr`, THE OCR_Worker SHALL retrieve the `original_file_url` from the Orchestrator state row.
2. WHEN the source file is an image (PNG, JPG, TIFF) or a scanned PDF, THE OCR_Worker SHALL send the file bytes to GPT-4o Vision using the OpenAI API and receive raw extracted text.
3. WHEN the Tenant tier is GROWTH or ENTERPRISE and the file is a native (text-based) PDF, THE OCR_Worker SHALL use Google Document AI instead of GPT-4o Vision.
4. WHEN OCR extraction completes successfully, THE OCR_Worker SHALL store the raw extracted text in the `extracted_data` field and advance the state to `EXTRACTION`.
5. WHEN OCR extraction completes, THE OCR_Worker SHALL publish the state ID to `forwardos.extraction` within 500 milliseconds.
6. IF the OpenAI API returns an error status, THEN THE OCR_Worker SHALL call `failStep` on the Orchestrator with a descriptive error message.
7. THE OCR_Worker SHALL read the OpenAI API key exclusively from the `OPENAI_API_KEY` environment variable and SHALL NOT hardcode any credentials.
8. THE OCR_Worker SHALL log the state ID, tenant ID, file type, and API response status at INFO level for every invocation.

---

### Requirement 3: AI Extraction Worker — Real Implementation

**User Story:** As a freight forwarder, I want structured freight fields (shipper, consignee, B/L number, HS code, etc.) to be extracted from OCR text automatically, so that I do not need to key in data manually.

#### Acceptance Criteria

1. WHEN the Extraction_Worker receives a state ID from `forwardos.extraction`, THE Extraction_Worker SHALL retrieve the raw OCR text from the Orchestrator state row.
2. THE Extraction_Worker SHALL send a structured prompt to GPT-4o mini requesting JSON output containing standard freight fields: `shipper`, `consignee`, `notify_party`, `vessel`, `voyage`, `port_of_loading`, `port_of_discharge`, `bill_of_lading_no`, `container_no`, `description`, `gross_weight_kg`, `measurement_cbm`, `hs_code`, `invoice_no`, `invoice_date`, `total_value`, `currency`.
3. WHEN GPT-4o mini returns a valid JSON response, THE Extraction_Worker SHALL parse the response and store the structured fields in the `extracted_data` column.
4. THE Extraction_Worker SHALL compute a Confidence_Score between 0.00 and 100.00 based on the ratio of non-null extracted fields to total expected fields.
5. WHEN the Confidence_Score is below 70.00, THE Extraction_Worker SHALL call `markForReview` on the Orchestrator and set `status = NEEDS_REVIEW` before advancing to `TEMPLATE_MATCHING`.
6. WHEN extraction completes successfully, THE Extraction_Worker SHALL advance the state to `TEMPLATE_MATCHING` and publish to `forwardos.template-matching`.
7. THE Extraction_Worker SHALL use GPT-4o mini model identifier `gpt-4o-mini` and SHALL make the model name configurable via the `OPENAI_EXTRACTION_MODEL` environment variable with a default of `gpt-4o-mini`.
8. THE Extraction_Worker SHALL retry the OpenAI API call once on a 429 (rate-limit) response with a 2-second delay before treating it as a permanent failure.
9. FOR ALL valid OCR text inputs, the Extraction_Worker parsing then serializing then parsing the resulting JSON SHALL produce an equivalent structured object (round-trip property).

---

### Requirement 4: Template Matching Worker

**User Story:** As a freight forwarder, I want the correct JasperReports template to be automatically selected for each document based on trade lane and document type, so that generated PDFs match the required carrier format.

#### Acceptance Criteria

1. WHEN the Template_Worker receives a state ID from `forwardos.template-matching`, THE Template_Worker SHALL read `extracted_data.port_of_loading`, `extracted_data.port_of_discharge`, and the detected document type from the Orchestrator state row.
2. THE Template_Worker SHALL query the `templates` table for a match on `(lane, carrier, doc_type)` scoped to the Tenant's templates first, then fall back to global templates (`is_global = true`).
3. WHEN a matching Template is found, THE Template_Worker SHALL store the template ID in the Orchestrator state row, advance the state to `DOCUMENT_GENERATION`, and publish to `forwardos.document-generation`.
4. IF no matching Template is found, THEN THE Template_Worker SHALL advance the state to `DOCUMENT_GENERATION` using the system default template for the detected document type.
5. THE Template_Worker SHALL log the matched template name, lane, and carrier at INFO level.

---

### Requirement 5: PDF Generation Worker — Real Implementation

**User Story:** As a freight forwarder, I want a properly formatted PDF document to be generated from the extracted fields using the matched template, so that I can send compliant documents to carriers and customs without reformatting.

#### Acceptance Criteria

1. WHEN the Generation_Worker receives a state ID from `forwardos.document-generation`, THE Generation_Worker SHALL load the matched JasperReports Template from the database and compile it using JasperReports.
2. THE Generation_Worker SHALL populate all Template parameters from the `extracted_data` JSON in the Orchestrator state row.
3. WHEN the Tenant's Tier is STARTER, THE Generation_Worker SHALL apply a "ForwardOS — Starter Plan" watermark diagonally across every page of the generated PDF.
4. WHEN the PDF is rendered, THE Generation_Worker SHALL upload the PDF bytes to Backblaze B2 using the path pattern `{tenantId}/{documentId}/{timestamp}_generated.pdf`.
5. WHEN the B2 upload completes, THE Generation_Worker SHALL store the B2 file URL in `generated_file_url` and advance the Orchestrator state to `COMPLETED`.
6. IF the JasperReports compile or fill step throws an exception, THEN THE Generation_Worker SHALL call `failStep` with a descriptive error and route the message to the DLQ.
7. THE Generation_Worker SHALL read Backblaze B2 credentials exclusively from `B2_APPLICATION_KEY_ID`, `B2_APPLICATION_KEY`, and `B2_BUCKET_NAME` environment variables.
8. THE Generation_Worker SHALL produce PDF output compliant with PDF/A-1b format for archival purposes.

---

### Requirement 6: Backblaze B2 Storage Integration

**User Story:** As a freight forwarder, I want all uploaded and generated files to be durably stored in cloud object storage, so that documents are never lost and can be retrieved at any time.

#### Acceptance Criteria

1. THE System SHALL integrate with Backblaze B2 using the S3-compatible API with the AWS SDK for Java v2.
2. WHEN a file is uploaded by a user, THE System SHALL store it in B2 at path `{tenantId}/originals/{documentId}/{filename}` and record the URL in the `Document.storagePath` column.
3. WHEN a generated PDF is produced, THE System SHALL store it in B2 at path `{tenantId}/generated/{documentId}/{timestamp}.pdf` and record the URL in `DocumentProcessingState.generatedFileUrl`.
4. THE System SHALL generate pre-signed URLs valid for 1 hour when serving file download links to authenticated users.
5. IF a B2 upload fails with a network error, THEN THE System SHALL retry the upload up to 3 times with exponential backoff before treating it as a permanent failure.
6. THE System SHALL read B2 credentials exclusively from environment variables and SHALL NOT store credentials in code or configuration files.
7. THE System SHALL fall back to local filesystem storage when `B2_APPLICATION_KEY_ID` is not set, enabling local development without cloud credentials.

---

### Requirement 7: Email Ingestion (IMAP Poller)

**User Story:** As a freight forwarder, I want the system to automatically read my email inbox and process freight document attachments, so that I do not need to manually upload files I already receive by email.

#### Acceptance Criteria

1. THE IMAP_Poller SHALL poll each active `email_inboxes` row on a configurable schedule (default: every 5 minutes) using read-only IMAP4 with TLS.
2. WHEN a new email with attachments is detected, THE IMAP_Poller SHALL check the `email_ingestion_logs` table for the email's `Message-ID` header to prevent duplicate processing.
3. IF the `Message-ID` already exists in `email_ingestion_logs`, THEN THE IMAP_Poller SHALL skip the email without creating any new records.
4. WHEN a new email with PDF, PNG, or JPG attachments is detected, THE IMAP_Poller SHALL store each attachment in B2 and create a Document + processing state row for each attachment.
5. WHEN ingestion completes for an email, THE IMAP_Poller SHALL insert a row into `email_ingestion_logs` recording the `message_id`, `inbox_id`, `attachments_count`, `documents_created`, and `status = PROCESSED`.
6. IF an IMAP connection error occurs, THEN THE IMAP_Poller SHALL log the error at ERROR level, skip that inbox for the current poll cycle, and update `email_inboxes.last_poll` to the current timestamp.
7. THE IMAP_Poller SHALL connect to IMAP servers exclusively in READ_ONLY mode and SHALL NOT delete or move any emails.
8. WHERE email_ingestion is enabled, THE System SHALL enforce inbox limits per Tier: STARTER (1 inbox), GROWTH (3 inboxes), ENTERPRISE (unlimited).
9. THE IMAP_Poller SHALL read IMAP credentials from the encrypted `imap_password_encrypted` column using AES-256-GCM with the key from the `INBOX_ENCRYPTION_KEY` environment variable.

---

### Requirement 8: Stripe Billing Integration

**User Story:** As a platform operator, I want subscriptions and payments to be managed through Stripe, so that tenant access is automatically gated by active billing without manual intervention.

#### Acceptance Criteria

1. THE System SHALL integrate with Stripe using the Stripe Java SDK and read the secret key from the `STRIPE_SECRET_KEY` environment variable.
2. WHEN a Stripe `customer.subscription.created` webhook is received, THE System SHALL update the corresponding Tenant's `tier`, `stripe_subscription_id`, and `stripe_customer_id` fields.
3. WHEN a Stripe `customer.subscription.deleted` or `invoice.payment_failed` webhook is received, THE System SHALL downgrade the Tenant's tier to STARTER and log the event in `audit_logs`.
4. WHEN a Stripe `customer.subscription.updated` webhook is received, THE System SHALL update the Tenant's tier to reflect the new subscription plan.
5. THE System SHALL verify every incoming Stripe webhook signature using `STRIPE_WEBHOOK_SECRET` before processing the payload.
6. IF webhook signature verification fails, THEN THE System SHALL return HTTP 400 and log the failure without modifying any Tenant data.
7. THE System SHALL expose a `POST /api/billing/webhook` endpoint that accepts raw request bodies for Stripe webhook delivery.
8. THE System SHALL expose a `POST /api/billing/create-checkout-session` endpoint that creates a Stripe Checkout session for plan upgrades.

---

### Requirement 9: Full Multi-Tenancy with RLS

**User Story:** As a platform operator, I want all tenant data to be strictly isolated at both application and database levels, so that one tenant can never read or modify another tenant's documents, shipments, or users.

#### Acceptance Criteria

1. THE Backend SHALL set the `TenantContext` thread-local on every authenticated request by extracting the `tenant_id` claim from the JWT.
2. THE Backend SHALL clear the `TenantContext` in the `finally` block of the JWT filter after every request, preventing tenant context leakage between requests.
3. ALL repository queries for Tenant-scoped entities SHALL include a `tenantId` predicate sourced from `TenantContext.requireCurrentTenant()`.
4. THE System SHALL enable PostgreSQL Row-Level Security on all tenant-scoped tables using a `app.current_tenant_id` session variable set from the application connection.
5. WHEN a production request is processed, THE Backend SHALL execute `SET app.current_tenant_id = '{tenantId}'` on the JDBC connection before any query, and `RESET app.current_tenant_id` after.
6. THE System SHALL provide a Flyway migration that creates RLS policies on `documents`, `shipments`, `document_processing_state`, `share_links`, `templates`, `audit_logs`, and `email_inboxes` tables.
7. IF a request arrives without a valid tenant claim in the JWT, THEN THE Backend SHALL return HTTP 401 before executing any database query.
8. THE System SHALL enforce user-count limits per Tier: STARTER (2 users), GROWTH (8 users), ENTERPRISE (unlimited).

---

### Requirement 10: Role-Based Access Control (RBAC)

**User Story:** As an Admin, I want to assign roles to team members so that each person only has access to the operations their role permits.

#### Acceptance Criteria

1. THE System SHALL define four roles: ADMIN, OPERATOR, REVIEWER, and VIEWER, stored in the `users.role` column.
2. WHEN a request reaches a protected endpoint, THE Backend SHALL verify the requesting user's role satisfies the endpoint's minimum required role.
3. THE Backend SHALL permit ADMIN role to perform: user management, inbox configuration, template management, billing portal access, and all OPERATOR actions.
4. THE Backend SHALL permit OPERATOR role to perform: document upload, shipment creation, retry failed documents, and share link creation.
5. THE Backend SHALL permit REVIEWER role to perform: review and approve NEEDS_REVIEW documents, and all VIEWER actions.
6. THE Backend SHALL permit VIEWER role to perform: read-only access to documents, shipments, and analytics.
7. IF a user requests an action beyond their role, THEN THE Backend SHALL return HTTP 403 with a descriptive error message.
8. THE Backend SHALL expose a `GET /api/users` and `POST /api/users` endpoint restricted to ADMIN role for user management within the tenant.

---

### Requirement 11: Share Links

**User Story:** As a freight forwarder, I want to share a read-only link to a shipment or document with a partner (e.g., customs broker) without requiring them to log in, so that collaboration is frictionless.

#### Acceptance Criteria

1. WHEN an authenticated OPERATOR or ADMIN requests share link creation via `POST /api/share-links`, THE System SHALL generate a cryptographically random 32-byte token encoded as URL-safe Base64.
2. THE System SHALL store the token, `tenant_id`, optional `shipment_id`, optional `document_id`, `expires_at`, and `created_by` in the `share_links` table.
3. WHEN a request arrives at `GET /s/{token}`, THE System SHALL look up the token in `share_links` without requiring authentication.
4. IF the token does not exist, THEN THE System SHALL return HTTP 404.
5. IF the token exists but `expires_at` is in the past, THEN THE System SHALL return HTTP 410 (Gone).
6. WHEN a valid token is accessed, THE System SHALL increment `view_count`, return the document/shipment data as JSON, and set a `Cache-Control: no-store` header.
7. THE System SHALL permit share link expiry of 1 day, 7 days, or 30 days, selectable at creation time; STARTER tier share links SHALL always expire after 7 days maximum.
8. THE System SHALL expose `GET /api/share-links` for listing the current tenant's share links (restricted to OPERATOR+) and `DELETE /api/share-links/{id}` for revocation.

---

### Requirement 12: Analytics Dashboard

**User Story:** As a freight forwarder, I want to see daily and monthly statistics on document volumes, processing times, and extraction accuracy, so that I can monitor platform performance and billing usage.

#### Acceptance Criteria

1. THE Analytics_Job SHALL run nightly at 02:00 UTC using Spring `@Scheduled(cron = "0 0 2 * * *")` and aggregate per-tenant metrics for the previous calendar day.
2. THE Analytics_Job SHALL compute and store in `analytics_daily`: `tenant_id`, `date`, `documents_processed`, `documents_failed`, `documents_needs_review`, `avg_confidence_score`, `avg_processing_time_seconds`, `total_pages_ocr`.
3. THE System SHALL expose `GET /api/analytics/summary` returning current-month totals and percentage-of-tier-limit consumed for the authenticated tenant.
4. THE System SHALL expose `GET /api/analytics/daily?start=YYYY-MM-DD&end=YYYY-MM-DD` returning per-day breakdown for the requested date range (max 90 days).
5. THE Backend SHALL restrict both analytics endpoints to VIEWER role or higher (all authenticated users).
6. THE Frontend SHALL render an Analytics page with a bar chart of daily document volumes, a line chart of average confidence scores, and a tier-usage progress bar.
7. WHEN the Tenant has consumed 80% of their monthly document limit, THE Backend SHALL include a `tierLimitWarning: true` flag in the analytics summary response.

---

### Requirement 13: Dead Letter Queue (DLQ)

**User Story:** As a platform operator, I want failed messages to be captured in a dead letter queue so that no document is silently lost and failed jobs can be inspected and re-queued manually.

#### Acceptance Criteria

1. THE System SHALL declare a DLQ named `forwardos.dlq` in RabbitMQ as a durable queue.
2. THE System SHALL configure all four processing queues (`forwardos.ocr`, `forwardos.extraction`, `forwardos.template-matching`, `forwardos.document-generation`) with `x-dead-letter-exchange` pointing to the DLQ.
3. WHEN a message is rejected by a Worker with `requeue = false` after max retries, THE System SHALL route the message to `forwardos.dlq` automatically via RabbitMQ's dead-lettering mechanism.
4. THE System SHALL expose `GET /api/admin/dlq/count` and `POST /api/admin/dlq/requeue/{stateId}` endpoints restricted to ADMIN role.
5. WHEN a DLQ requeue is triggered, THE System SHALL reset the Orchestrator state to `UPLOADED` and re-publish to `forwardos.ocr`.
6. THE System SHALL include the original queue name and failure reason in the dead letter message headers.

---

### Requirement 14: REST API — Complete Endpoints

**User Story:** As a developer integrating ForwardOS with an external system, I want a complete, consistent REST API with proper status codes and validation, so that integration is predictable and robust.

#### Acceptance Criteria

1. THE Backend SHALL expose all API endpoints under the `/api` path prefix and return `application/json` responses.
2. WHEN a request body fails Bean Validation, THE Backend SHALL return HTTP 422 with a JSON body containing field-level error messages.
3. WHEN an entity is not found, THE Backend SHALL return HTTP 404 with a `{"error": "...", "path": "..."}` JSON body.
4. WHEN an unauthenticated request reaches a protected endpoint, THE Backend SHALL return HTTP 401.
5. WHEN a role-insufficient request reaches a role-restricted endpoint, THE Backend SHALL return HTTP 403.
6. THE Backend SHALL expose `GET /actuator/health` returning `{"status": "UP"}` without authentication, for health check monitoring.
7. THE Backend SHALL expose `GET /api/documents/{documentId}/download` that returns a pre-signed B2 URL for the generated file, restricted to authenticated users in the same tenant.
8. THE Backend SHALL expose `POST /api/shipments`, `GET /api/shipments`, `GET /api/shipments/{id}`, and `PATCH /api/shipments/{id}` endpoints for shipment management.
9. THE Backend SHALL expose `GET /api/templates` and `POST /api/templates` endpoints for ADMIN role to manage Templates.
10. THE Backend SHALL support CORS for the configured frontend origin (`FRONTEND_URL` environment variable, default `http://localhost:5173`).
11. ALL timestamp fields in API responses SHALL be serialized as ISO-8601 strings in UTC.
12. THE Backend SHALL include a structured error response format: `{"timestamp": "...", "status": N, "error": "...", "message": "...", "path": "..."}` for all error responses.

---

### Requirement 15: Frontend — Complete React SPA

**User Story:** As a freight forwarder, I want a professional, responsive web interface that lets me manage all aspects of document processing without needing technical knowledge, so that I can run my business efficiently.

#### Acceptance Criteria

1. THE Frontend SHALL implement a Login page with email/password form, error display, and automatic redirect to Dashboard on success.
2. THE Frontend SHALL implement a Dashboard page with a document list table showing filename, document type, current step, status badge, confidence score, and relative timestamp, with live polling every 5 seconds.
3. THE Frontend SHALL implement drag-and-drop file upload on the Upload page supporting PDF, PNG, and JPG files up to 10MB, with visual feedback during upload.
4. THE Frontend SHALL implement a Document Detail page showing a step-by-step progress timeline with icons indicating completed, current, pending, and failed states, along with the extracted data fields in a read-only form.
5. THE Frontend SHALL implement a Shipments page with a table of shipments, creation form, and document count per shipment.
6. THE Frontend SHALL implement a Share Links page where OPERATOR+ users can generate, view, and revoke share links.
7. THE Frontend SHALL implement an Analytics page with charts and a tier-usage progress bar.
8. THE Frontend SHALL implement a responsive Navbar with active-route highlighting, user name/role display, and logout button.
9. WHEN a user's JWT expires, THE Frontend SHALL automatically redirect to the Login page without showing an unhandled error.
10. THE Frontend SHALL display loading skeletons during data fetches and empty-state illustrations when no data exists.
11. THE Frontend SHALL support role-based UI: VIEWER users SHALL NOT see upload, share link creation, or retry buttons.
12. THE Frontend SHALL proxy all `/api` requests to the backend via the Vite development proxy, configured in `vite.config.js`.

---

### Requirement 16: Flyway Database Migrations

**User Story:** As a DevOps engineer, I want all schema changes to be managed as versioned Flyway migrations, so that the database schema is always reproducible and deployable without manual SQL execution.

#### Acceptance Criteria

1. THE System SHALL use Flyway with versioned migration files following the naming pattern `V{N}__{description}.sql`.
2. THE System SHALL provide separate migration sets for H2 (development) and PostgreSQL (production), sharing common migrations and overriding H2-incompatible syntax in a `dev/` subdirectory.
3. THE System SHALL provide a `V2__analytics_schema.sql` migration adding the `analytics_daily` table.
4. THE System SHALL provide a `V3__rls_policies.sql` migration (PostgreSQL only) enabling RLS and creating tenant-isolation policies on all tenant-scoped tables.
5. THE System SHALL provide a `V4__inbox_encryption.sql` migration adding the `imap_password_encrypted` column if not already present.
6. THE System SHALL provide a `V5__dev_seed_data.sql` migration (dev profile only) inserting a demo tenant, demo admin user (`demo@forwardos.com` / BCrypt hash of `demo123`), and sample templates.
7. WHEN the application starts, THE System SHALL apply all pending migrations before accepting requests, and SHALL fail startup if any migration fails.
8. THE System SHALL set `spring.flyway.baseline-on-migrate = true` and `out-of-order = false` to prevent accidental migration reordering.

---

### Requirement 17: Security Hardening

**User Story:** As a platform operator, I want the system to follow security best practices so that tenant data is protected from common web attacks and unauthorized access.

#### Acceptance Criteria

1. THE Backend SHALL enforce HTTPS in production by setting the `Strict-Transport-Security` header via Spring Security headers configuration.
2. THE Backend SHALL set `Secure` and `SameSite=Strict` attributes on the `jwt_token` cookie in production (when `spring.profiles.active = prod`).
3. THE Backend SHALL validate all file uploads by checking magic bytes (not just file extension) and rejecting non-PDF/image files with HTTP 415.
4. THE Backend SHALL limit file upload size to 10MB per file and 50MB per request as configured in `application.yml`.
5. THE Backend SHALL sanitize all user-supplied string inputs (filenames, reference numbers) to prevent path traversal using `FilenameUtils.getName()`.
6. THE Backend SHALL enforce JWT expiry by rejecting tokens where the `exp` claim is in the past.
7. THE Backend SHALL log every authentication failure at WARN level with the client IP address.
8. THE System SHALL store all secrets (JWT secret, API keys, database passwords) exclusively in environment variables and SHALL fail startup with a clear error if any required secret is missing.
9. IF a Tenant exceeds their document limit, THEN THE Backend SHALL return HTTP 429 with a `{"error": "Document limit reached", "limit": N, "upgrade_url": "..."}` JSON body.

---

### Requirement 18: Observability and Health

**User Story:** As a DevOps engineer, I want the system to expose health checks, structured logs, and graceful shutdown behavior, so that I can confidently operate it in production.

#### Acceptance Criteria

1. THE Backend SHALL expose `GET /actuator/health` with detailed component health: database, RabbitMQ, and disk space.
2. THE Backend SHALL expose `GET /actuator/metrics` restricted to ADMIN role for Prometheus scraping.
3. THE Backend SHALL produce structured JSON logs in production, including `tenantId`, `userId`, `requestId`, and processing step context on every log line.
4. WHEN the JVM receives a SIGTERM, THE Backend SHALL complete in-flight HTTP requests within 30 seconds before shutting down (graceful shutdown via `server.shutdown = graceful`).
5. WHEN the JVM receives a SIGTERM, THE Backend SHALL stop consuming from RabbitMQ queues after completing the current message.
6. THE Backend SHALL add a unique `X-Request-Id` header to every HTTP response for distributed tracing.
7. THE Backend SHALL log the processing pipeline step transitions at INFO level with duration in milliseconds.

---

### Requirement 19: Production Configuration

**User Story:** As a DevOps engineer, I want all production configuration to be externalized in environment variables with no hardcoded defaults in production, so that the system can be deployed securely across environments.

#### Acceptance Criteria

1. THE System SHALL provide an updated `.env.example` file documenting every required and optional environment variable.
2. THE System SHALL provide a `docker-compose.yml` for local development including PostgreSQL and RabbitMQ services.
3. THE System SHALL provide a `docker-compose.prod.yml` for production deployment with health check definitions.
4. THE Backend SHALL configure Hikari connection pool with `maximum-pool-size = 10`, `minimum-idle = 2`, and `connection-timeout = 10000` in production.
5. THE Backend SHALL fail startup with a descriptive error if `OPENAI_API_KEY`, `B2_APPLICATION_KEY_ID`, or `JWT_SECRET` are absent in the `prod` profile.
6. THE Backend SHALL use Java 21 virtual threads (`spring.threads.virtual.enabled = true`) for all HTTP request handling.
7. THE System SHALL provide a `COMPLETE_IMPLEMENTATION_CHECKLIST.md` at the project root listing every feature with ✅ Done or ❌ Missing status.

---

### Requirement 20: COMPLETE_IMPLEMENTATION_CHECKLIST.md

**User Story:** As the project owner, I want a single authoritative checklist file at the project root enumerating every feature, so that I can audit implementation completeness at a glance.

#### Acceptance Criteria

1. THE System SHALL provide a `COMPLETE_IMPLEMENTATION_CHECKLIST.md` file at the repository root.
2. THE Checklist SHALL include one row per feature area: OCR Worker, Extraction Worker, Template Matching Worker, Generation Worker, B2 Storage, IMAP Email Ingestion, Stripe Billing, Multi-Tenancy (RLS), RBAC, Share Links, Analytics, DLQ, REST API completeness, Frontend pages, Flyway Migrations, Security hardening, and Observability.
3. EACH row SHALL be marked ✅ Done if the feature is fully implemented or ❌ Missing if it is not yet implemented.
4. THE Checklist SHALL include a "How to Run" section with commands for local development startup.
