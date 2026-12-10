# Java Full Stack Development — Stage 2 & Stage 3 Exercises

Completed submission for Stage 2 (MongoDB) and Stage 3 (Spring Boot Foundations + MongoDB Integration) based on the training repository (`sist-springboot-28`).

## Repository Structure

```text
Java FSD Exercise/
├── .gitignore
├── README.md
├── 00-MongoDB-Exercises/
│   └── MongoDB-Exercises.md
├── 01-Spring-Boot-User-Management/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── User-Management-Guide.html
├── 02-Spring-Boot-Employee-Management/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── Employee-Management-Guide.html
└── 03-Spring-Boot-Approval-Workflow/
    ├── pom.xml
    ├── mvnw / mvnw.cmd
    ├── src/
    │   ├── main/
    │   └── test/
    └── Approval-Workflow-Guide.html
```

## Quick Start

> Ensure local **MongoDB Server** is running on `mongodb://localhost:27017`.

### 1. MongoDB Exercises (`00-MongoDB-Exercises/MongoDB-Exercises.md`)
- Covers **Approval Workflow** (`practice.md` E1–E15) and **Bank Database** (`MongoDB_Practice_Guide.pdf` CRUD Q8–Q31, Aggregations 1–8, Indexing Q32–Q47).
- Verified against local **MongoDB 9.0.8** (`127.0.0.1:27017`).

### 2. User Management API (`01-Spring-Boot-User-Management`) — Spring Data MongoDB
```powershell
cd 01-Spring-Boot-User-Management
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/user_management` (collection: `users`)
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Path: `/api/users`

### 3. Employee Management API (`02-Spring-Boot-Employee-Management`) — Spring Data MongoDB
```powershell
cd 02-Spring-Boot-Employee-Management
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/employee_management` (collection: `employees`)
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Path: `/api/employees`

### 4. Approval Workflow API (`03-Spring-Boot-Approval-Workflow`) — Two MongoDB Collections
```powershell
cd 03-Spring-Boot-Approval-Workflow
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/approval_flow_db` (two collections only: `users`, `requests`)
- Sample Extended JSON files: `src/main/resources/sample-data/users.json` (7 docs) and `src/main/resources/sample-data/requests.json` (13 docs) — auto-seeded if collections are empty
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Paths: `/api/users`, `/api/requests`
