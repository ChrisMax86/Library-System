# Library Management System

A web-based library management application for managing books, library accounts, and borrowing/return transactions. The application combines a browser-based interface with a Java backend API and uses MongoDB for application records alongside Neo4j for graph-based relationships.

## Overview

The Maxino Library Management System provides separate dashboard experiences for administrators and library users. Administrators can manage book records, accounts, and borrowing records. Users can browse and search the catalog, borrow available books, and view their own borrowing activity.

The backend maintains book copy availability and borrowing status, while the frontend communicates with the backend through HTTP API requests.

## Features

### User interface
- Login page
- Administrator dashboard
- User dashboard
- Catalog search by title, author, category, or ISBN
- Dashboard statistics and borrowing status display

### Book catalog management
- View the book catalog and individual book records
- Add books with title, author, category, ISBN, and copy count
- Update book information and copy counts
- Delete book records
- Track total copies and available copies
- Validate changes to copy counts against copies currently borrowed

### Account management
- Create, view, update, and delete account records
- Account email normalization
- Duplicate email checking during account creation and update
- Account roles (`admin` and `user`)
- User classifications (`student`, `visitor`, `employee`, and `admin`)

### Borrowing and returns
- Borrow books that are available
- Limit of **5 active books per user**
- Prevent borrowing the same book again while it is already borrowed by that user
- Check availability before processing borrowing
- Track borrowing records and timestamps
- Mark borrowing records as returned
- Record return details, including the returning administrator where applicable
- Delete borrowing-history records through the supported administrative workflow
- Update book availability when a book is borrowed or returned

### Authentication
- Login endpoint with email/password verification
- Password hashes stored using BCrypt (via jBCrypt)
- Password hash is excluded from login responses
- Frontend login-state and role-based dashboard routing

## Technology Stack

| Area | Technology |
|---|---|
| Frontend | HTML5, CSS3, Vanilla JavaScript |
| Backend | Java |
| Java version | Java 17 |
| Build / dependency management | Maven |
| HTTP server | Java `HttpServer` (`com.sun.net.httpserver`) |
| Primary document database | MongoDB |
| Graph database | Neo4j |
| MongoDB Java driver | 5.1.0 |
| Neo4j Java driver | 6.1.0 |
| JSON handling | Gson 2.11.0 |
| Password hashing library | jBCrypt 0.4 |

## Architecture

```text
Browser
  |
  | HTML / CSS / JavaScript
  | HTTP requests
  v
Java HTTP API (localhost:8081)
  |
  +--> AccountService ------> MongoDB (accounts)
  |
  +--> BookService --------> MongoDB (books)
  |
  +--> BorrowingService ---> MongoDB (borrowings)
  |          |
  |          +------------> BookService (copy availability)
  |
  +--> Neo4jService -------> Neo4j graph database
```

The backend is implemented with Java's built-in HTTP server rather than a framework such as Spring Boot. API handlers are defined in `LibraryApiServer.java` and delegate data operations to service classes.

## Project Structure

```text
Library System/
├── frontend/
│   ├── admin-dashboard.html
│   ├── login.html
│   ├── user-dashboard.html
│   ├── css/
│   │   ├── common.css
│   │   ├── dashboard.css
│   │   └── login.css
│   └── js/
│       ├── admin-dashboard.js
│       ├── login.js
│       ├── storage.js
│       └── user-dashboard.js
└── backend/
    ├── pom.xml
    └── src/main/java/com/maxino/library/
        ├── AccountService.java
        ├── BookService.java
        ├── BorrowingService.java
        ├── JsonUtil.java
        ├── LibraryApiServer.java
        ├── MongoConfig.java
        ├── Neo4jConfig.java
        └── Neo4jService.java
```

## Backend Components

### `LibraryApiServer.java`
Starts the HTTP API on port `8081`, registers API contexts, handles request methods, validation, response generation, and CORS/OPTIONS handling.

### `AccountService.java`
Provides account operations backed by MongoDB, including lookup, creation, update, deletion, email lookup and password verification.

### `BookService.java`
Provides book operations backed by MongoDB and manages total and available copy counts. It also synchronizes book-related graph operations with Neo4j.

### `BorrowingService.java`
Handles borrowing rules and borrowing records, including the five-book limit, availability checks, duplicate active borrowing checks, return processing, and history deletion.

### `Neo4jService.java`
Maintains graph-side records and relationships for users, books, and borrowing activity.

### `MongoConfig.java`
Configures the MongoDB client and database.

### `Neo4jConfig.java`
Configures the Neo4j driver and connectivity.

### `JsonUtil.java`
Provides JSON conversion helpers for MongoDB documents and API responses, including identifier conversion.

## Database Configuration

### MongoDB

The inspected configuration uses:

- Connection: `mongodb://localhost:27017`
- Database: `MaxinoLibraryDB`

The application uses MongoDB collections including:

- `accounts`
- `books`
- `borrowings`

### Neo4j

The application connects to Neo4j using the Bolt protocol. The inspected configuration uses:

- Connection: `bolt://localhost:7687`
- Username configured in `Neo4jConfig.java`

**Before publishing or deploying, replace hardcoded credentials with environment-based configuration and rotate any password that has already been committed or publicly exposed.**

## API Reference

The backend registers the following API paths:

| Endpoint | Supported operations / purpose |
|---|---|
| `/api/login` | Login using email and password |
| `/api/books` | List books, create books |
| `/api/books/{id}` | Retrieve, update, or delete a book |
| `/api/accounts` | List and create accounts |
| `/api/accounts/{id}` | Retrieve, update, or delete an account |
| `/api/borrowings` | List borrowing records and create borrowing records |
| `/api/borrowings/user/{userId}` | Retrieve borrowing records for a user |
| `/api/borrowings/...` | Additional borrowing actions, including return/history operations |

The exact request and response formats are defined in `LibraryApiServer.java` and the corresponding service classes.

## Borrowing Rules

The current implementation includes these rules:

- A user can have up to **5 active borrowed books**.
- A user cannot borrow the same book again while an active borrowing record exists for that book.
- A book must exist and have available copies to be borrowed.
- Borrowing decreases the available-copy count.
- Returning a book restores its available-copy count.
- Returned borrowing records retain return status and related return details.
- When book copy totals are edited, the new total cannot be set below the number of copies currently borrowed.

## Requirements

- Java 17 or compatible JDK
- Maven
- MongoDB
- Neo4j
- A modern web browser

## Local Setup

### 1. Clone the repository

```bash
git clone https://github.com/ChrisMax86/Library-System.git
cd Library-System
```

If the source is inside the repository's `Library System` directory, navigate into that directory first.

### 2. Start MongoDB

Ensure MongoDB is running locally on the configured connection:

```text
mongodb://localhost:27017
```

The configured database is `MaxinoLibraryDB`.

### 3. Start Neo4j

Start your Neo4j instance and ensure the Bolt endpoint is available at:

```text
bolt://localhost:7687
```

Configure credentials appropriately. Do not use the credentials from any publicly committed source code.

### 4. Build the backend

From the backend directory:

```bash
cd backend
mvn clean package
```

### 5. Run the backend

Run the compiled application using the project's main class:

```text
com.maxino.library.LibraryApiServer
```

The API is configured to listen on port `8081`.

### 6. Open the frontend

Open the frontend login page through a local web server or the project's intended frontend hosting method. The frontend API configuration in `frontend/js/storage.js` points to:

```text
http://localhost:8081/api
```

Make sure the backend is running before using the dashboards.

## Security Notes

This project is an academic and development application. The source inspected for this README does **not** establish production-grade security.

Before deploying or exposing the application to the internet:

- Remove hardcoded database credentials and rotate any exposed credentials.
- Implement server-side authentication and authorization for protected API operations; frontend role checks alone are not sufficient.
- Review account and borrowing endpoints to ensure users cannot access or modify other users' records without authorization.
- Use HTTPS for deployments.
- Review CORS configuration.
- Add appropriate rate limiting and input validation.
- Avoid committing real user data or database dumps.
- Review secret and commit history before publishing a public repository.

## Academic Project

This project demonstrates frontend development, backend API development using Java, database integration with MongoDB and Neo4j, account management, book inventory logic, and borrowing/return workflows.

## License

No license is included by default. Add a license file if you intend to specify permissions for reuse or redistribution.
