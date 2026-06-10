# Tasks

## Task 1: Backend Infrastructure — Dependencies, Config, and Base Setup
- [x] 1.1 Update pom.xml with all required dependencies (JasperReports, AWS SDK v2 for B2, Stripe Java SDK, OpenAI HTTP client, JavaMail, Actuator, Logback JSON encoder, iText/PDFBox)
- [x] 1.2 Update application.yml with CORS, graceful shutdown, Actuator, virtual threads, structured logging config
- [x] 1.3 Update application-prod.yml with mandatory secret validation, Hikari pool settings, HTTPS headers
- [x] 1.4 Update application-dev.yml for H2 with dev-safe defaults
- [x] 1.5 Add new Flyway migrations: V2__analytics_schema.sql, V3__rls_policies.sql (prod), V4__inbox_encryption.sql, V5__dev_seed_data.sql
- [x] 1.6 Update WorkerQueueConfig.java with DLQ declarations and dead-letter-exchange bindings
- [x] 1.7 Create GlobalExceptionHandler with structured error responses (422, 404, 401, 403, 429)
- [x] 1.8 Add RequestIdFilter to add X-Request-Id to every response
- [x] 1.9 Add RLS interceptor: TenantRlsInterceptor that sets app.current_tenant_id on JDBC connection
- [x] 1.10 Update WebMvcConfig to read FRONTEND_URL from environment variable

## Task 2: Backblaze B2 Storage Integration
- [x] 2.1 Create B2StorageService with AWS SDK v2 S3-compatible client, pre-signed URLs, retry with exponential backoff
- [x] 2.2 Implement local filesystem fallback when B2_APPLICATION_KEY_ID is not set
- [x] 2.3 Update FileStorageService to delegate to B2StorageService for uploads
- [x] 2.4 Add B2 upload for originals: path {tenantId}/originals/{documentId}/{filename}
- [x] 2.5 Add B2 upload for generated PDFs: path {tenantId}/generated/{documentId}/{timestamp}.pdf
- [x] 2.6 Implement GET /api/documents/{documentId}/download returning pre-signed URL

## Task 3: Real OCR Worker (GPT-4o Vision)
- [x] 3.1 Create OpenAiClient service wrapping HTTP calls to OpenAI API with key from OPENAI_API_KEY env var
- [x] 3.2 Replace SimulatedOcrWorker with RealOcrWorker: read file from B2, send to GPT-4o Vision, store raw text in extracted_data
- [x] 3.3 Handle image (PNG/JPG/TIFF) vs text-based PDF detection by magic bytes
- [x] 3.4 Implement Growth/Enterprise tier routing to Google Document AI stub (configurable)
- [x] 3.5 On API error: call failStep with descriptive message; on success: advance to EXTRACTION and publish to forwardos.extraction

## Task 4: Real AI Extraction Worker (GPT-4o mini)
- [x] 4.1 Replace SimulatedExtractionWorker with RealExtractionWorker
- [x] 4.2 Implement structured prompt requesting all 17 freight fields as JSON
- [x] 4.3 Parse GPT-4o mini JSON response and store in extracted_data column
- [x] 4.4 Compute confidence score: count non-null fields / total fields * 100
- [x] 4.5 If confidence < 70, call markForReview; then advance to TEMPLATE_MATCHING regardless
- [x] 4.6 Implement 429 retry with 2-second delay
- [x] 4.7 Model configurable via OPENAI_EXTRACTION_MODEL env var (default: gpt-4o-mini)

## Task 5: Template Matching Worker
- [x] 5.1 Replace SimulatedTemplateWorker with RealTemplateMatchingWorker
- [x] 5.2 Parse extracted_data JSON to get port_of_loading, port_of_discharge, doc_type
- [x] 5.3 Query templates table: tenant-scoped first, then global fallback
- [x] 5.4 If no match, use system default template for the doc_type
- [x] 5.5 Store matched template ID in extracted_data, advance to DOCUMENT_GENERATION

## Task 6: PDF Generation Worker (JasperReports + Watermark)
- [x] 6.1 Replace SimulatedGenerationWorker with RealGenerationWorker
- [x] 6.2 Load JasperReports JRXML template from database, compile and fill with extracted data
- [x] 6.3 For STARTER tier: apply diagonal "ForwardOS — Starter Plan" watermark using iText/PDFBox
- [x] 6.4 Upload generated PDF to B2 at path {tenantId}/generated/{documentId}/{timestamp}.pdf
- [x] 6.5 Store generated_file_url in state, advance to COMPLETED
- [x] 6.6 Create default JRXML templates for BL, CI, PL document types

## Task 7: Email Ingestion (IMAP Poller)
- [x] 7.1 Create EmailInbox domain entity and EmailIngestionLog domain entity
- [x] 7.2 Create EmailInboxRepository and EmailIngestionLogRepository
- [x] 7.3 Create IMapPollerService: poll all active inboxes on 5-minute schedule, READ_ONLY mode
- [x] 7.4 Implement Message-ID deduplication check against email_ingestion_logs
- [x] 7.5 For new emails: store attachments in B2, create Document + processing state for each
- [x] 7.6 AES-256-GCM encryption/decryption for imap_password_encrypted using INBOX_ENCRYPTION_KEY env var
- [x] 7.7 Enforce inbox limits per tier (STARTER: 1, GROWTH: 3, ENTERPRISE: unlimited)
- [x] 7.8 Create EmailInboxController: CRUD for inboxes (ADMIN only)

## Task 8: Stripe Billing Integration
- [x] 8.1 Add Stripe Java SDK dependency and StripeConfig bean
- [x] 8.2 Create StripeWebhookController: POST /api/billing/webhook (raw body, signature verification)
- [x] 8.3 Handle subscription.created, subscription.updated, subscription.deleted, invoice.payment_failed events
- [x] 8.4 Create POST /api/billing/create-checkout-session endpoint
- [x] 8.5 Update Tenant tier on webhook events; log to audit_logs on downgrade

## Task 9: Full RBAC Implementation
- [x] 9.1 Create RoleHierarchy bean: ADMIN > OPERATOR > REVIEWER > VIEWER
- [x] 9.2 Annotate all endpoints with @PreAuthorize using role hierarchy
- [x] 9.3 Create UserManagementController: GET /api/users, POST /api/users (ADMIN only)
- [x] 9.4 Enforce user count limits per tier (STARTER: 2, GROWTH: 8, ENTERPRISE: unlimited)
- [x] 9.5 Return HTTP 403 with descriptive message on role violation

## Task 10: Share Links
- [x] 10.1 Create ShareLinkService: generate 32-byte cryptographically random token, enforce STARTER 7-day max
- [x] 10.2 Create ShareLinkController: POST /api/share-links, GET /api/share-links, DELETE /api/share-links/{id}
- [x] 10.3 Create public GET /s/{token} endpoint: no auth required, increment view_count, return data
- [x] 10.4 Return HTTP 404 for unknown token, HTTP 410 for expired token
- [x] 10.5 Add Cache-Control: no-store header on share link responses

## Task 11: Analytics
- [x] 11.1 Create AnalyticsDaily domain entity and repository
- [x] 11.2 Create AnalyticsAggregationJob: @Scheduled nightly at 02:00 UTC, aggregate per-tenant metrics
- [x] 11.3 Create AnalyticsController: GET /api/analytics/summary, GET /api/analytics/daily
- [x] 11.4 Include tierLimitWarning flag when 80% of monthly limit consumed
- [x] 11.5 Add V2__analytics_schema.sql migration for analytics_daily table

## Task 12: Shipments REST API
- [x] 12.1 Create ShipmentController: POST /api/shipments, GET /api/shipments, GET /api/shipments/{id}, PATCH /api/shipments/{id}
- [x] 12.2 Return document count per shipment in GET responses
- [x] 12.3 Add validation: referenceNo uniqueness per tenant

## Task 13: Templates REST API
- [x] 13.1 Create TemplateController: GET /api/templates, POST /api/templates (ADMIN only)
- [x] 13.2 Validate JRXML content on upload

## Task 14: DLQ Management API
- [x] 14.1 Create DlqController: GET /api/admin/dlq/count, POST /api/admin/dlq/requeue/{stateId} (ADMIN only)
- [x] 14.2 Implement requeue: reset state to UPLOADED, re-publish to forwardos.ocr

## Task 15: Security Hardening
- [x] 15.1 Add file magic bytes validation in FileUploadController (reject non-PDF/image with HTTP 415)
- [x] 15.2 Add filename sanitization using FilenameUtils.getName()
- [x] 15.3 Add HSTS header in SecurityConfig for production profile
- [x] 15.4 Log authentication failures at WARN level with client IP
- [x] 15.5 Add HTTP 429 response with upgrade URL when document limit exceeded
- [x] 15.6 Validate mandatory secrets on startup in prod profile (fail-fast)
- [x] 15.7 Add /actuator/health as public endpoint; restrict /actuator/metrics to ADMIN

## Task 16: Observability
- [x] 16.1 Configure structured JSON logging for production (Logback + logstash-logback-encoder)
- [x] 16.2 Add MDC fields: tenantId, userId, requestId to all log lines
- [x] 16.3 Configure graceful shutdown: server.shutdown=graceful, timeout 30s
- [x] 16.4 Log pipeline step transitions with duration in milliseconds
- [x] 16.5 Add Spring Actuator with health indicators for DB, RabbitMQ, diskspace

## Task 17: Frontend — Complete React SPA
- [~] 17.1 Update App.jsx with all routes: /login, /dashboard, /upload, /documents/:id, /shipments, /share-links, /analytics
- [~] 17.2 Update AuthContext to handle JWT expiry and auto-redirect to login
- [~] 17.3 Update Dashboard with loading skeletons, empty state, role-aware UI (hide upload for VIEWER)
- [~] 17.4 Update Upload page with real drag-and-drop (dragover, drop events), 10MB validation
- [~] 17.5 Update DocumentDetail with full step timeline, extracted data fields display, retry button (OPERATOR+)
- [~] 17.6 Create Shipments page: table with creation form and document count
- [~] 17.7 Create ShareLinks page: generate, list, revoke links (OPERATOR+)
- [~] 17.8 Create Analytics page: bar chart (daily volumes), line chart (confidence), tier progress bar
- [~] 17.9 Update Navbar with active-route highlighting, user name/role display
- [~] 17.10 Add Recharts or Chart.js dependency for analytics charts
- [~] 17.11 Update vite.config.js to proxy /s/ path to backend

## Task 18: Production Config and Docker
- [~] 18.1 Update .env.example with all required and optional environment variables
- [~] 18.2 Update docker-compose.yml with PostgreSQL and RabbitMQ for local dev
- [~] 18.3 Create docker-compose.prod.yml with health checks
- [~] 18.4 Verify V3__rls_policies.sql exists in prod migration directory

## Task 19: Manual Retry Orchestrator
- [~] 19.1 Update OrchestratorController /retry endpoint to properly reset state and re-publish
- [~] 19.2 Ensure StepTransitionService allows FAILED → UPLOADED transition for retry
- [~] 19.3 Add retry endpoint to security config (OPERATOR+ only)

## Task 20: COMPLETE_IMPLEMENTATION_CHECKLIST.md
- [~] 20.1 Create COMPLETE_IMPLEMENTATION_CHECKLIST.md at project root with all 20 requirements
- [~] 20.2 Mark each item with accurate ✅ Done or ❌ Missing status
- [~] 20.3 Include "How to Run" section with local development commands
