# Order Management System (GestionApp)

An internal web application where employees order products or services for their office, and administrators review the orders, handle return requests and manage employee accounts.

> **Status:** design phase. The code hasn't started yet.

## Main features

- **Accounts created by admins only**, activated through an emailed invitation link
- **Orders** (product or service) following the lifecycle *pending → confirmed → delivered*, or *cancelled*
- **Return requests** for delivered products, within 7 days
- **Four-eyes principle:** an admin can never approve their own orders
- **Audit log** of every important action
- **Notifications** when an employee's orders or return requests change

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Security (JWT in `httpOnly` cookies, CSRF protection) |
| Database | PostgreSQL 16, Flyway migrations |
| Frontend | Angular 22 |
| Infrastructure | Docker, Docker Compose, Nginx |

## Repository structure

```
├── backend/    Spring Boot API        (coming in Phase 3)
└── frontend/   Angular application    (coming in Phase 7)
```
