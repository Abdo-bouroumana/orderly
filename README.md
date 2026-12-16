# Order Management System (GestionApp)

An internal web application where employees order products or services for their office, and administrators review the orders, handle return requests and manage employee accounts.

> **Status:** the backend and the frontend are complete; deployment comes next.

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
| Backend | Java 21, Spring Boot 4.1, Spring Security (JWT in `httpOnly` cookies) |
| Database | PostgreSQL 18, Flyway migrations |
| Frontend | Angular 22, Tailwind CSS 4, spartan-ui |
| Infrastructure | Docker, Docker Compose, Nginx |

## Repository structure

```
├── backend/    Spring Boot API
└── frontend/   Angular application    (see frontend/README.md)
```
