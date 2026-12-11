# Java Full Stack Development — Stage 2 & Stage 3 Exercises

Completed submission for Stage 2 (MongoDB) and Stage 3 (Spring Boot Foundations + MongoDB Integration) based on the training repository (`sist-springboot-28`).

## Repository Structure

```text
Java_FSD_Exercise/
├── .gitignore
├── README.md
├── 00-MongoDB-Exercises/
│   └── MongoDB-Exercises.md
├── User_management/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── User-Management-Guide.html
├── Employee_management/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── Employee-Management-Guide.html
├── Approval_workflow/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── Approval-Workflow-Guide.html
├── approval-workflow-httponly-cookie-csrf/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── docker-compose.yml
│   ├── sample-data/
│   └── src/
│       └── main/
└── chennai-ride-app/
    ├── build.bat / build.sh
    ├── README.md
    ├── output.txt
    └── src/
        └── com/ridehailing/
```

## Quick Start

> Ensure local **MongoDB Server** is running on `mongodb://localhost:27017`.

### 1. MongoDB Exercises (`00-MongoDB-Exercises/MongoDB-Exercises.md`)
- Covers **Approval Workflow** (`practice.md` E1–E15) and **Bank Database** (`MongoDB_Practice_Guide.pdf` CRUD Q8–Q31, Aggregations 1–8, Indexing Q32–Q47).
- Verified against local **MongoDB 9.0.8** (`127.0.0.1:27017`).

### 2. User Management API (`User_management`) — Spring Data MongoDB
```powershell
cd User_management
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/user_management` (collection: `users`)
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Path: `/api/users`

### 3. Employee Management API (`Employee_management`) — Spring Data MongoDB
```powershell
cd Employee_management
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/employee_management` (collection: `employees`)
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Path: `/api/employees`

### 4. Approval Workflow API (`Approval_workflow`) — Two MongoDB Collections
```powershell
cd Approval_workflow
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `mongodb://localhost:27017/approval_flow_db` (two collections only: `users`, `requests`)
- Sample Extended JSON files: `src/main/resources/sample-data/users.json` (7 docs) and `src/main/resources/sample-data/requests.json` (13 docs) — auto-seeded if collections are empty
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Base Paths: `/api/users`, `/api/requests`

### 5. Approval Workflow API with HttpOnly Cookie Auth & CSRF (`approval-workflow-httponly-cookie-csrf`)
```powershell
cd approval-workflow-httponly-cookie-csrf
.\mvnw.cmd spring-boot:run
```
- MongoDB Database: `${MONGODB_URI:mongodb://localhost:27017/approval_flow_db}` (`users`, `requests`)
- Auth: Spring Security stateful-less JWT stored in `HttpOnly` cookie (`AUTH_TOKEN`) + CSRF cookie `XSRF-TOKEN` / header `X-XSRF-TOKEN` (`springdoc.swagger-ui.csrf.enabled=true`)
- Endpoints: `/api/auth/**`, `/api/users/**`, `/api/requests/**`, Swagger UI: `http://localhost:8080/swagger-ui/index.html`

### 6. Chennai Ride App (`chennai-ride-app`) — Core Java 17 OOPs Engine
```powershell
cd chennai-ride-app
.\build.bat
```
- Zero external libraries, deterministic `SimulatedClock` & seeded `Random`, `BigDecimal` `Money`, 28 automated checks (`SelfCheck`) + 12 simulated-day scenarios (`ChennaiRideApp`), plus `--interactive` mode (`ConsoleMenu`).
