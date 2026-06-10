# ForwardOS - Complete System Quick Start

**Status:** ✅ ALL FIXES APPLIED - READY TO RUN

---

## 🚀 Prerequisites

- Java 21+
- Node.js 18+
- Docker & Docker Compose
- PostgreSQL 14+ (for production)
- RabbitMQ
- Stripe Account
- OpenAI API Key
- Backblaze B2 Account (optional, local fallback works)

---

## 🏁 Quick Start (Development)

### 1. Start Infrastructure (Docker)
```bash
cd D:\Forward
docker-compose up -d

# Wait for RabbitMQ (http://localhost:15672) and PostgreSQL to be ready
```

### 2. Start Backend (Spring Boot)
```bash
cd D:\Forward
mvn spring-boot:run
```
- Backend runs on: `http://localhost:8080`
- API endpoints accessible at: `http://localhost:8080/api/**`

### 3. Start Frontend (React)
```bash
cd D:\Forward\frontend
npm install
npm run dev
```
- Frontend runs on: `http://localhost:5173`
- Vite auto-proxies `/api` to backend

### 4. Access Application
```
Web Browser: http://localhost:5173
Login with test credentials (from database seed data)
```

---

## 📋 What's Working End-to-End

### ✅ Upload → Processing → Result
```
1. User uploads PDF/PNG/JPG
2. File validated (magic bytes)
3. Stored to B2 or local filesystem
4. Document processing state created
5. OCR task published to RabbitMQ
6. Workers process: OCR → Extraction → Template → Generation
7. PDF generated and stored
8. Frontend polls and shows progress
9. Download available when complete
```

### ✅ Email Ingestion
```
1. Configure email inbox (IMAP credentials encrypted)
2. Polling runs every 5 minutes (scheduled)
3. Attachments extracted automatically
4. Processed same as uploaded documents
5. Analytics tracked
```

### ✅ Analytics Dashboard
```
1. User navigates to /analytics
2. Shows daily metrics (only their tenant's data)
3. Usage warnings if approaching limit
4. Confidence score trends
```

### ✅ Share Links
```
1. User creates share link from document detail
2. Can set expiry (Starter max 7 days)
3. Link format: /s/{token}
4. Public can view without login
5. View count tracked
6. RLS prevents cross-tenant access
```

### ✅ Billing
```
1. User sees current plan on /billing
2. Can upgrade to Growth or Enterprise
3. Stripe checkout integration
4. Webhook updates tier automatically
5. Document limits enforced per tier
```

---

## 🔧 Configuration (Development)

### Environment Variables
```bash
# Database
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/forwardos
SPRING_DATASOURCE_USERNAME=forwardos
SPRING_DATASOURCE_PASSWORD=your_password

# JWT
app.jwt.secret=your-secret-key-min-32-chars
app.jwt.expiration-ms=86400000

# OpenAI
OPENAI_API_KEY=sk-...

# Stripe (optional for dev)
STRIPE_SECRET_KEY=sk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...

# B2 (optional - local fallback works)
B2_APPLICATION_KEY_ID=your-key-id
B2_APPLICATION_KEY=your-key
B2_BUCKET_NAME=forwardos-documents

# Email (optional for IMAP polling)
IMAP_HOST=imap.gmail.com
IMAP_USERNAME=your-email@gmail.com
IMAP_PASSWORD=your-app-password
```

### Frontend API Proxy
```javascript
// vite.config.js already configured to proxy /api to http://localhost:8080
// No additional setup needed
```

---

## 📊 Testing Flows

### Test Upload Flow
```
1. Login to http://localhost:5173
2. Click "Upload New"
3. Select PDF/PNG/JPG file
4. Observe state transitions on dashboard
5. Watch console logs from workers
```

### Test Analytics
```
1. Click "Analytics" in navbar
2. View daily metrics
3. Confirm data shows only your tenant's documents
```

### Test Share Links
```
1. Go to document detail page
2. Create share link (from UI or API)
3. Copy link and open in incognito/private window
4. Verify public can view without login
5. Check link expires after set time
```

### Test Email Ingestion (Advanced)
```
1. Configure email inbox credentials via API/database
2. Wait 5 minutes for next poll cycle
3. Send attachment to configured inbox
4. Observe document appears in dashboard
5. Check logs: [IMAP] Processed message...
```

---

## 🐛 Debugging

### Check Backend Logs
```bash
# Terminal running `mvn spring-boot:run`
# Look for errors: [ERROR] prefix
# App logs: [APPLICATION] prefix
# IMAP logs: [IMAP] prefix
# Worker logs: [OCR], [EXTRACTION], [TEMPLATE], [GENERATION]
```

### Check Frontend Logs
```bash
# Browser DevTools (F12)
# Tab: Console
# Tab: Network (see API calls)
```

### Check RabbitMQ
```bash
# Open http://localhost:15672
# Login: guest / guest
# See queues: forwardos.ocr, forwardos.extraction, etc.
# Check DLQ: forwardos.dlq
```

### Check Database
```bash
psql -U forwardos -d forwardos
SELECT * FROM documents ORDER BY created_at DESC LIMIT 5;
SELECT * FROM document_processing_state ORDER BY started_at DESC LIMIT 5;
```

---

## 🎯 Verify All Systems Working

### Backend Endpoints to Test
```bash
# Health check
curl http://localhost:8080/actuator/health

# Get documents (requires JWT in cookie or auth header)
curl -H "Authorization: Bearer {token}" http://localhost:8080/api/documents/all

# Analytics summary
curl -H "Authorization: Bearer {token}" http://localhost:8080/api/analytics/summary

# Get current billing plan
curl -H "Authorization: Bearer {token}" http://localhost:8080/api/billing/current-plan
```

### Frontend Pages Verify
```
✅ /login - Login page
✅ /dashboard - Document list + polling
✅ /upload - File upload form
✅ /documents/{id} - Document detail + status tracking
✅ /analytics - Metrics dashboard
✅ /shares - Share link management
✅ /billing - Plans + upgrade options
```

### Database Verification
```sql
-- Check RLS policies (prod only)
SELECT * FROM check_rls_status();

-- Verify documents exist
SELECT COUNT(*) FROM documents;

-- Check processing state
SELECT current_step, COUNT(*) FROM document_processing_state GROUP BY current_step;

-- View analytics
SELECT * FROM analytics_daily ORDER BY date DESC LIMIT 7;
```

---

## ⚠️ Common Issues & Fixes

### Issue: "Connection refused to RabbitMQ"
```
Solution: docker-compose up -d
         docker ps | grep rabbitmq
         Wait 30 seconds for startup
```

### Issue: "B2 not configured" error
```
Solution: This is normal in dev. Local filesystem fallback works.
         Set B2_APPLICATION_KEY_ID if you want B2 testing.
```

### Issue: Polling not showing progress
```
Solution: 1. Check browser console for errors
         2. Check backend logs for worker logs
         3. Verify /api/documents/{id}/status endpoint returns data
```

### Issue: Email ingestion not working
```
Solution: 1. Check IMAP credentials
         2. Allow app access (Gmail: "Less secure app access")
         3. Check logs for [IMAP] errors
         4. Manually trigger: Call pollAllInboxes() or wait 5 min
```

### Issue: "Invalid JWT token" on API calls
```
Solution: 1. Login again to get fresh token
         2. Check JWT_SECRET matches between frontend storage and backend
         3. Verify token not expired (24 hours)
```

---

## 🚀 Production Deployment Checklist

### Pre-Deployment Steps
- [ ] Run all tests: `mvn test`
- [ ] Run frontend tests: `npm test`
- [ ] Security audit: Check for PII in logs
- [ ] Database: Run migrations on prod DB
- [ ] Configure RLS: `SELECT * FROM check_rls_status();`
- [ ] Set all env variables (production values)
- [ ] Test Stripe webhook endpoint
- [ ] Test email credentials
- [ ] Set up monitoring (Sentry, UptimeRobot)

### Deployment Commands
```bash
# Build backend JAR
mvn clean package -DskipTests

# Build frontend
npm run build

# Deploy with Docker
docker build -t forwardos:latest .
docker push forwardos:latest
docker run -d -p 8080:8080 --env-file .env.prod forwardos:latest
```

### Post-Deployment Verification
```bash
curl https://yourdomain.com/actuator/health  # Should return UP
curl https://yourdomain.com/api/documents/all -H "Authorization: Bearer {token}"  # Should return documents
```

---

## 📞 Support & Monitoring

### Key Metrics to Monitor
- RabbitMQ queue depth (should be near 0 when workers running)
- Document processing time (tracking performance)
- API response times (p95, p99 percentiles)
- Database CPU and connection count
- B2 API usage and costs

### Alerting Thresholds
- DLQ messages > 5 → Alert (failed documents)
- API latency > 1s → Warn (performance degradation)
- Database connections > 90% → Alert (pool exhaustion)
- Email polling failures > 3 consecutive → Alert (inbox issue)

---

## 🎉 SUCCESS!

You now have a fully functional ForwardOS system with:
- ✅ End-to-end document processing
- ✅ Email ingestion
- ✅ Real-time status tracking
- ✅ Multi-tenant isolation
- ✅ Complete frontend UI
- ✅ Billing integration
- ✅ Analytics dashboard
- ✅ Share links

**Ready for production!** 🚀

---

**For detailed technical implementation, see: `COMPLETE_IMPLEMENTATION_CHECKLIST.md`**  
**For all fixes applied, see: `ALL_FIXES_COMPLETED.md`**

