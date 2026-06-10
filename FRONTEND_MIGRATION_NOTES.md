# Frontend Migration Notes: Thymeleaf to React + Tailwind

The frontend architecture has been successfully migrated from server-side rendered Thymeleaf templates to a modern Single Page Application (SPA) built with React, Vite, and Tailwind CSS.

## Running the Application

Since the frontend and backend are now decoupled, you need to run two separate servers during development.

### 1. Start the Spring Boot Backend (Port 8080)
Open a terminal in the root directory (`d:\Forward`):
```bash
mvn spring-boot:run
```
*Note: Make sure RabbitMQ and your database are running via Docker Compose (`docker-compose up -d`).*

### 2. Start the React Frontend (Port 5173)
Open a second terminal in the frontend directory (`d:\Forward\frontend`):
```bash
npm run dev
```

The React app will be available at `http://localhost:5173`. 
The Vite development server is configured to automatically proxy all requests starting with `/api` to `http://localhost:8080`, avoiding CORS issues during development while matching the production path structure.

## Authentication Architecture

We retained the highly secure HTTP-Only Cookie approach from the Thymeleaf version:
1. **Login**: User submits credentials to `POST /api/auth/login`.
2. **Response**: The backend verifies credentials, generates a JWT, and sets it as an `HttpOnly` cookie named `jwt_token`. It also returns user metadata in the JSON body.
3. **Storage**: The React app stores the non-sensitive user metadata in `localStorage` (`forwardos_user`) for UI display and routing purposes (e.g., showing the tenant name, protecting routes).
4. **Subsequent Requests**: Because Axios is configured with `withCredentials: true`, the browser automatically attaches the `HttpOnly` cookie to all API requests. The React app never has direct access to the raw JWT token string, preventing XSS attacks.
5. **Logout**: User clicks logout, triggering `POST /api/auth/logout`. The backend clears the cookie. The React app clears `localStorage` and redirects to `/login`.

## API Documentation Summary

The Spring Boot backend is now purely a REST API. The following endpoints are actively consumed by the React app:

### Authentication
- `POST /api/auth/login`
  - Body: `{ email, password }`
  - Returns: `{ token, userId, tenantId, email, role, tenantName }` + `HttpOnly Cookie`
- `POST /api/auth/logout`
  - Returns: `{ message: "Logged out successfully" }` + Clears Cookie

### Documents
- `GET /api/documents/all`
  - Returns: `[ { id, originalFilename, status, startedAt, ... } ]`
- `POST /api/documents/upload`
  - Body: `multipart/form-data` with `file`
  - Returns: `200 OK`
- `GET /api/documents/{id}/status`
  - Returns: `{ id, status, currentStep, errorMessage, ... }`

## Important Changes Made
1. **Removed Thymeleaf**: Completely stripped out `spring-boot-starter-thymeleaf`, deleted the `DashboardController`, and removed all `.html` templates from `src/main/resources/templates`.
2. **CORS Configuration**: Updated `WebMvcConfig` to globally allow cross-origin requests from `http://localhost:5173` with credentials enabled.
3. **Tailwind CSS**: Established a global Tailwind theme.
4. **Status Badges**: Created a reusable `<StatusBadge />` component that dynamically colors based on the orchestrator step.
5. **Real-time Polling**: Implemented a 3-second polling mechanism in `DocumentDetail.jsx` that automatically stops when the document reaches a terminal state (`COMPLETED` or `FAILED`).
