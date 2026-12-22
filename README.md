# Expense Tracker API (Spring Boot + MySQL + JWT)

## 📌 Project Overview

Expense Tracker API is a secured RESTful backend built with Spring Boot. Users register and log in to receive a JWT, then use it to manage their own expenses. The API provides expense CRUD, search, spending analytics, budget tracking, monthly reports and CSV export, backed by a MySQL database.

This project is a migration of my earlier console-based application, [Expense-Tracker-Java-MySQL](https://github.com/Summu12322/Expense-Tracker-Java-MySQL), from plain Java + JDBC to a layered Spring Boot architecture using Spring Data JPA and stateless JWT authentication.

---

## 🔄 What Changed from the Console Version

| Console version | Spring Boot version |
|---|---|
| `Scanner` menu in `Main.java` | REST controllers (`@RestController`) |
| JDBC + hand-written SQL in DAO classes | Spring Data JPA repositories |
| `DBConnection` utility | `application.properties` + auto-configured DataSource |
| SHA-256 password hashing | BCrypt (salted) password hashing |
| No authentication | Stateless JWT authentication with Spring Security |
| `amount DOUBLE`, duplicate `date` / `expense_date` columns | `DECIMAL(10,2)` amounts, single `expense_date` column |
| Input validation with `Scanner` checks | Bean Validation (`@Valid`) on request DTOs |
| `printStackTrace()` | Global exception handling with JSON error responses |

---

## 🚀 Features

### Authentication & Security
* User registration and login
* BCrypt password hashing
* Stateless JWT authentication (`Authorization: Bearer <token>`)
* The user is identified from the token, never from a request parameter
* Every expense query is scoped by `user_id`, so users cannot read, edit or delete each other's data (another user's expense returns `404`)

### Expense Management
* Add, view (list and single), update and delete expenses
* Search by title or category

### Analytics & Reporting
* Total spending
* Category-wise spending
* Budget status (spent, remaining, % used, exceeded flag)
* Dashboard summary (count, total, highest, average)
* Monthly expense report

### Export
* Download all expenses as a CSV file

### API Quality
* DTO-based requests and responses (entities and password hashes are never exposed)
* Request validation with clear error messages
* Centralised exception handling with consistent JSON errors

---

## 🛠 Technologies Used

* Java 21
* Spring Boot, Spring Web (REST)
* Spring Security + JWT (jjwt)
* Spring Data JPA / Hibernate
* MySQL
* Bean Validation
* Maven
* Eclipse IDE (Spring Tools)
* Git & GitHub

---

## 📂 Project Structure

```text
src/main/java/com/sumant/expensetracker
│
├── ExpenseTrackerApiApplication.java
│
├── controller
│   ├── AuthController.java
│   └── ExpenseController.java
│
├── service
│   ├── ExpenseService.java
│   └── UserService.java
│
├── repository
│   ├── ExpenseRepository.java
│   └── UserRepository.java
│
├── entity
│   ├── Expense.java
│   └── User.java
│
├── dto
│   ├── ExpenseRequest / ExpenseResponse
│   ├── RegisterRequest / LoginRequest / UserResponse / AuthResponse
│   ├── CategoryTotalResponse
│   ├── DashboardSummaryResponse
│   └── BudgetStatusResponse
│
├── security
│   ├── JwtService.java
│   ├── JwtAuthFilter.java
│   └── SecurityConfig.java
│
├── exception
│   ├── GlobalExceptionHandler.java
│   ├── ErrorResponse.java
│   └── ResourceNotFound / DuplicateUsername / InvalidCredentials exceptions
│
└── config
    └── PasswordConfig.java
```

---

## 🗄 Database Schema

### users

| Column   | Type         | Constraints          |
| -------- | ------------ | -------------------- |
| id       | INT          | PK, AUTO_INCREMENT   |
| username | VARCHAR(100) | UNIQUE, NOT NULL     |
| password | VARCHAR(255) | NOT NULL (BCrypt)    |

### expenses

| Column       | Type          | Constraints              |
| ------------ | ------------- | ------------------------ |
| id           | INT           | PK, AUTO_INCREMENT       |
| title        | VARCHAR(255)  | NOT NULL                 |
| amount       | DECIMAL(10,2) | NOT NULL                 |
| category     | VARCHAR(100)  |                          |
| expense_date | DATE          |                          |
| user_id      | INT           | FK → users(id), NOT NULL |

---

## ▶ How to Run

1. Clone the repository:

```bash
git clone https://github.com/Summu12322/expense-tracker-springboot.git
cd expense-tracker-springboot
```

2. Make sure MySQL is running locally. The database `expense_tracker_v2` is created automatically (`createDatabaseIfNotExist=true`), and Hibernate creates the tables on startup (`spring.jpa.hibernate.ddl-auto=update`).

3. Create `src/main/resources/application-local.properties` with your MySQL password and a JWT secret (at least 32 characters). This file is listed in `.gitignore` and is never committed:

```properties
spring.datasource.password=YOUR_PASSWORD
jwt.secret=REPLACE_WITH_A_LONG_RANDOM_STRING_OF_AT_LEAST_32_CHARACTERS
```

If your MySQL username is not `root`, change `spring.datasource.username` in `application.properties`. Tokens are valid for 24 hours by default (override with `jwt.expiration-ms`).

4. Run the application:

```bash
./mvnw spring-boot:run
```

Or run `ExpenseTrackerApiApplication` from your IDE. The API starts on `http://localhost:8081`.

---

## 🔑 Authentication Flow

1. **Register** or **log in** to receive a token:

```http
POST /api/auth/login
Content-Type: application/json

{ "username": "sumant", "password": "secret123" }
```

```json
{ "token": "eyJhbGciOi...", "id": 1, "username": "sumant" }
```

2. Send the token on every other request:

```http
GET /api/expenses
Authorization: Bearer eyJhbGciOi...
```

Requests without a valid token receive `401 Unauthorized`.

---

## 📡 API Endpoints

### Authentication (public)

| Method | Endpoint             | Description                      |
| ------ | -------------------- | -------------------------------- |
| POST   | `/api/auth/register` | Register a user, returns a token |
| POST   | `/api/auth/login`    | Log in, returns a token          |

### Expenses (Bearer token required)

| Method | Endpoint                               | Description                      |
| ------ | -------------------------------------- | -------------------------------- |
| POST   | `/api/expenses`                        | Add an expense                   |
| GET    | `/api/expenses`                        | List expenses (newest first)     |
| GET    | `/api/expenses/{id}`                   | Get a single expense             |
| PUT    | `/api/expenses/{id}`                   | Update an expense                |
| DELETE | `/api/expenses/{id}`                   | Delete an expense                |
| GET    | `/api/expenses/search?keyword=`        | Search by title or category      |
| GET    | `/api/expenses/summary/total`          | Total spending                   |
| GET    | `/api/expenses/summary/category`       | Category-wise spending           |
| GET    | `/api/expenses/summary/budget?budget=` | Budget status                    |
| GET    | `/api/expenses/summary/dashboard`      | Dashboard summary                |
| GET    | `/api/expenses/report/monthly`         | Monthly report (`year`, `month`) |
| GET    | `/api/expenses/export`                 | Download CSV report              |

### Example Requests

**Register**

```http
POST /api/auth/register
Content-Type: application/json

{ "username": "sumant", "password": "secret123" }
```

**Add expense**

```http
POST /api/expenses
Authorization: Bearer <token>
Content-Type: application/json

{
  "title": "Lunch",
  "amount": 250.50,
  "category": "Food",
  "expenseDate": "2026-12-21"
}
```

**Error response format**

```json
{
  "status": 404,
  "message": "Expense not found",
  "timestamp": "2026-12-21T18:30:00"
}
```

---

## 🔐 Security

* Passwords are hashed with BCrypt before being stored.
* Authentication is stateless: a JWT filter validates the token and sets the user for each request.
* Every expense query is scoped by `user_id`, so users cannot read, edit or delete each other's data. Accessing another user's expense returns `404`.
* Responses use DTOs, so password hashes are never returned.
* The JWT secret and database password are kept in `application-local.properties`, which is not committed.

---

## 🗺 Roadmap

- [x] Spring Security + JWT authentication
- [ ] Unit tests with JUnit and Mockito
- [ ] Swagger / OpenAPI documentation
- [ ] Pagination for expense listing
- [ ] Docker support and cloud deployment
- [ ] Flyway database migrations

---

## 👨‍💻 Author

**Sumant Singh Mankotia**

Computer Science Engineer

GitHub: https://github.com/Summu12322
