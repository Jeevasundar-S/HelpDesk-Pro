# HelpDesk Pro
## 🚀 Live Demo

**Live Website:** https://helpdesk-pro-b1jm.onrender.com

**GitHub Repository:** https://github.com/Jeevasundar-S/HelpDesk-Pro

You can access the deployed HelpDesk Pro application using the live website link above.

Full-stack academic project: Java 21 + Spring Boot 3.5 + Spring Data JPA + MySQL + Bootstrap 5 + JavaScript.

## Run locally
1. Install JDK 21, Maven and MySQL 8.
2. Open `src/main/resources/application.properties` and replace `YOUR_MYSQL_PASSWORD` with your MySQL password.
3. In this project folder run `mvn spring-boot:run`.
4. Visit http://localhost:8080.

Hibernate creates the tables: `users`, `tickets`, `ticket_messages`, `ticket_history`, and `ticket_attachments`.

## Demo logins
All passwords are `Password@123`:
- customer — REQUESTER
- agent — AGENT
- lead — TEAM_LEAD
- admin — ADMIN

## Included functionality
Login/logout, role-checked endpoints, ticket creation and unique reference generation, optional file upload (5 MB; image/PDF/text), requester ticket history, agent queue, assignment, priority and status updates, status-transition validation, conversation comments, timestamped audit history, search/filter, dashboard metrics and agent workload, admin user creation API.

## Status transitions
OPEN -> ASSIGNED / IN_PROGRESS
ASSIGNED -> IN_PROGRESS / WAITING_FOR_REQUESTER / OPEN
IN_PROGRESS -> WAITING_FOR_REQUESTER / RESOLVED / ASSIGNED
WAITING_FOR_REQUESTER -> IN_PROGRESS / RESOLVED
RESOLVED -> IN_PROGRESS (reopen)

## Notes
This is a runnable learning-project baseline. For production, add CSRF protection, login rate limiting, password reset, pagination, virus scanning, stricter file validation, centralized exception handling, transactional service boundaries, automated tests, HTTPS and secret management. The admin user-creation API is available at `POST /api/users` and is restricted to ADMIN.
