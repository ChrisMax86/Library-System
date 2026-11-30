// LibraryApiServer.java
package com.maxino.library;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bson.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class LibraryApiServer {

    public static void main(String[] args) throws Exception {
        Neo4jService neo4jService = new Neo4jService();

        BookService bookService = new BookService();
        AccountService accountService = new AccountService();

        BorrowingService borrowingService =
                new BorrowingService(
                        bookService,
                        neo4jService
        );

        HttpServer server = HttpServer.create(
                new InetSocketAddress(8081),
                0
        );

        server.createContext("/api/books",
                exchange -> handleBooks(exchange, bookService, neo4jService));

        server.createContext("/api/accounts",
                exchange -> handleAccounts(exchange, accountService, neo4jService));

        server.createContext("/api/borrowings",
                exchange -> handleBorrowings(
                        exchange,
                        borrowingService
                ));

        server.createContext("/api/login",
                exchange -> handleLogin(exchange, accountService));

        server.setExecutor(null);

        System.out.println("============================================");
        System.out.println("Maxino Library Management System API");
        System.out.println("API server running at http://localhost:8081");
        System.out.println("Books:      http://localhost:8081/api/books");
        System.out.println("Accounts:   http://localhost:8081/api/accounts");
        System.out.println("Borrowings: http://localhost:8081/api/borrowings");
        System.out.println("Login:      http://localhost:8081/api/login");
        System.out.println("============================================");

        server.start();
    }

    private static void handleLogin(
            HttpExchange exchange,
            AccountService accountService
    ) throws IOException {
        if (handleOptions(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod();

        if (!"POST".equals(method)) {
            sendJson(
                    exchange,
                    405,
                    error("Method not allowed.")
            );
            return;
        }

        try {
            String body = readBody(exchange);
            Document request = JsonUtil.fromJson(body);

            String email = request.getString("email");
            String password = request.getString("password");

            if (isBlank(email) || isBlank(password)) {
                sendJson(
                        exchange,
                        400,
                        error("Email and password are required.")
                );
                return;
            }

            boolean ok = accountService.verifyPassword(email, password);

            if (!ok) {
                sendJson(
                        exchange,
                        401,
                        error("Invalid email or password.")
                );
                return;
            }

            Document account = accountService.getByEmail(email);

            account.remove("passwordHash");

            sendJson(
                    exchange,
                    200,
                    JsonUtil.toJson(account)
            );

        } catch (Exception e) {
            e.printStackTrace();
            sendJson(
                    exchange,
                    500,
                    error("Server error: " + e.getMessage())
            );
        }
    }

        private static void handleBooks(
                HttpExchange exchange,
                BookService bookService,
                Neo4jService neo4jService
        ) throws IOException {

        if (handleOptions(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod();
        String id = getIdFromPath(
                exchange.getRequestURI().getPath(),
                "/api/books"
        );

        try {
            switch (method) {
                case "GET" -> {
                    if (id == null) {
                        List<Document> books = bookService.getAll();

                        sendJson(
                                exchange,
                                200,
                                JsonUtil.toJson(books)
                        );
                    } else {
                        Document book = bookService.getById(id);

                        if (book == null) {
                            sendJson(
                                    exchange,
                                    404,
                                    error("Book not found.")
                            );
                            return;
                        }

                        sendJson(
                                exchange,
                                200,
                                JsonUtil.toJson(book)
                        );
                    }
                }

                case "POST" -> {
                    Document book = JsonUtil.fromJson(
                            readBody(exchange)
                    );

                    validateBook(book);

                    book.remove("_id");
                    book.remove("availableCopies");

                    bookService.create(
                        book,
                        neo4jService
                );

                    sendJson(
                            exchange,
                            201,
                            message("Book added successfully.")
                    );
                }

                case "PUT" -> {
                    if (id == null) {
                        sendJson(
                                exchange,
                                400,
                                error("Book ID is required.")
                        );
                        return;
                    }

                    Document existingBook = bookService.getById(id);

                    if (existingBook == null) {
                        sendJson(
                                exchange,
                                404,
                                error("Book not found.")
                        );
                        return;
                    }

                    Document updates = JsonUtil.fromJson(
                            readBody(exchange)
                    );

                    updates.remove("_id");
                    updates.remove("availableCopies");

                    validateBook(updates);

                    int oldTotal = existingBook.getInteger(
                            "totalCopies",
                            0
                    );

                    int oldAvailable = existingBook.getInteger(
                            "availableCopies",
                            0
                    );

                    int newTotal = updates.getInteger(
                            "totalCopies",
                            oldTotal
                    );

                    int borrowedCopies = oldTotal - oldAvailable;

                    if (newTotal < borrowedCopies) {
                        sendJson(
                                exchange,
                                400,
                                error(
                                        "Total copies cannot be less than "
                                                + "the number currently borrowed."
                                )
                        );
                        return;
                    }

                    updates.put(
                            "availableCopies",
                            newTotal - borrowedCopies
                    );

                    bookService.update(
                        id,
                        updates,
                        neo4jService
                );

                    sendJson(
                            exchange,
                            200,
                            message("Book updated successfully.")
                    );
                }

                case "DELETE" -> {
                    if (id == null) {
                        sendJson(
                                exchange,
                                400,
                                error("Book ID is required.")
                        );
                        return;
                    }

                    boolean deleted =
                        bookService.delete(
                                id,
                                neo4jService
                        );

                    if (!deleted) {
                        sendJson(
                                exchange,
                                404,
                                error("Book not found.")
                        );
                        return;
                    }

                    sendJson(
                            exchange,
                            200,
                            message("Book deleted successfully.")
                    );
                }

                default -> sendJson(
                        exchange,
                        405,
                        error("Method not allowed.")
                );
            }
        } catch (IllegalArgumentException e) {
            sendJson(
                    exchange,
                    400,
                    error(e.getMessage())
            );
        } catch (Exception e) {
            e.printStackTrace();

            sendJson(
                    exchange,
                    500,
                    error("Server error: " + e.getMessage())
            );
        }
    }

    private static void handleAccounts(
        HttpExchange exchange,
        AccountService accountService,
        Neo4jService neo4jService
) throws IOException {

        if (handleOptions(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod();
        String id = getIdFromPath(
                exchange.getRequestURI().getPath(),
                "/api/accounts"
        );

        try {
            switch (method) {
                case "GET" -> {
                    if (id == null) {
                        List<Document> accounts =
                                accountService.getAll();

                        sendJson(
                                exchange,
                                200,
                                JsonUtil.toJson(accounts)
                        );
                    } else {
                        Document account =
                                accountService.getById(id);

                        if (account == null) {
                            sendJson(
                                    exchange,
                                    404,
                                    error("Account not found.")
                            );
                            return;
                        }

                        account.remove("passwordHash");

                        sendJson(
                                exchange,
                                200,
                                JsonUtil.toJson(account)
                        );
                    }
                }

                case "POST" -> {
                    Document account = JsonUtil.fromJson(
                            readBody(exchange)
                    );

                    validateAccount(account);

                    String email = account.getString("email")
                            .trim()
                            .toLowerCase();

                    if (accountService.getByEmail(email) != null) {
                        sendJson(
                                exchange,
                                409,
                                error(
                                        "An account with this email "
                                                + "already exists."
                                )
                        );
                        return;
                    }

                    account.remove("_id");
                    account.put("email", email);

                    accountService.create(
                        account,
                        neo4jService
                );

                    sendJson(
                            exchange,
                            201,
                            message("Account created successfully.")
                    );
                }

                case "PUT" -> {
                    if (id == null) {
                        sendJson(
                                exchange,
                                400,
                                error("Account ID is required.")
                        );
                        return;
                    }

                    Document existingAccount =
                            accountService.getById(id);

                    if (existingAccount == null) {
                        sendJson(
                                exchange,
                                404,
                                error("Account not found.")
                        );
                        return;
                    }

                    Document updates = JsonUtil.fromJson(
                            readBody(exchange)
                    );

                    validateAccount(updates);

                    String email = updates.getString("email")
                            .trim()
                            .toLowerCase();

                    Document accountWithSameEmail =
                            accountService.getByEmail(email);

                    if (accountWithSameEmail != null
                            && !accountWithSameEmail
                            .getObjectId("_id")
                            .toHexString()
                            .equals(id)) {

                        sendJson(
                                exchange,
                                409,
                                error(
                                        "An account with this email "
                                                + "already exists."
                                )
                        );
                        return;
                    }

                    updates.remove("_id");
                    updates.put("email", email);

                    accountService.update(
                        id,
                        updates,
                        neo4jService
                );

                    sendJson(
                            exchange,
                            200,
                            message("Account updated successfully.")
                    );
                }

                case "DELETE" -> {
                    if (id == null) {
                        sendJson(
                                exchange,
                                400,
                                error("Account ID is required.")
                        );
                        return;
                    }

                    boolean deleted =
                        accountService.delete(
                                id,
                                neo4jService
                        );

                    if (!deleted) {
                        sendJson(
                                exchange,
                                404,
                                error("Account not found.")
                        );
                        return;
                    }

                    sendJson(
                            exchange,
                            200,
                            message("Account deleted successfully.")
                    );
                }

                default -> sendJson(
                        exchange,
                        405,
                        error("Method not allowed.")
                );
            }
        } catch (IllegalArgumentException e) {
            sendJson(
                    exchange,
                    400,
                    error(e.getMessage())
            );
        } catch (Exception e) {
            e.printStackTrace();

            sendJson(
                    exchange,
                    500,
                    error("Server error: " + e.getMessage())
            );
        }
    }

    private static void handleBorrowings(
        HttpExchange exchange,
        BorrowingService borrowingService
) throws IOException {

    if (handleOptions(exchange)) {
        return;
    }

    String method = exchange.getRequestMethod();
    String path = exchange.getRequestURI().getPath();

    try {
        if ("GET".equals(method)) {
            String userId = getUserIdFromBorrowingPath(path);

            if (userId != null) {
                List<Document> borrowings =
                        borrowingService.getByUser(userId);

                sendJson(
                        exchange,
                        200,
                        JsonUtil.toJson(borrowings)
                );
                return;
            }

            List<Document> borrowings =
                    borrowingService.getAll();

            sendJson(
                    exchange,
                    200,
                    JsonUtil.toJson(borrowings)
            );

            return;
        }

        if ("POST".equals(method)) {
            Document request = JsonUtil.fromJson(
                    readBody(exchange)
            );

            String userId = request.getString("userId");
            String bookId = request.getString("bookId");

            if (isBlank(userId) || isBlank(bookId)) {
                sendJson(
                        exchange,
                        400,
                        error("userId and bookId are required.")
                );
                return;
            }

            String result = borrowingService.borrow(
                    userId,
                    bookId
            );

            switch (result) {
                case "OK" -> sendJson(
                        exchange,
                        201,
                        message("Book borrowed successfully.")
                );

                case "LIMIT_REACHED" -> sendJson(
                        exchange,
                        400,
                        error(
                                "Borrowing limit reached. "
                                        + "A user can borrow only 5 books."
                        )
                );

                case "ALREADY_BORROWED" -> sendJson(
                        exchange,
                        400,
                        error(
                                "This user already borrowed this book."
                        )
                );

                case "UNAVAILABLE" -> sendJson(
                        exchange,
                        400,
                        error("This book is unavailable.")
                );

                default -> sendJson(
                        exchange,
                        400,
                        error("Unable to borrow this book.")
                );
            }

            return;
        }

                        if ("DELETE".equals(method)) {
            String borrowingId = getIdFromPath(
                    path,
                    "/api/borrowings"
            );

            if (borrowingId == null) {
                sendJson(
                        exchange,
                        400,
                        error("Borrowing ID is required.")
                );
                return;
            }

            String body = readBody(exchange);
            Document request = JsonUtil.fromJson(body);

            String adminId = request.getString("adminId");

            if (isBlank(adminId)) {
                sendJson(
                        exchange,
                        400,
                        error("adminId is required.")
                );
                return;
            }

            // permanent: true → delete returned record from history
            // otherwise → mark as returned (Clear Return)
            boolean permanent = Boolean.TRUE.equals(
                    request.getBoolean("permanent")
            );

            if (permanent) {
                boolean deleted = borrowingService.deleteHistory(
                        borrowingId,
                        adminId
                );

                if (!deleted) {
                    sendJson(
                            exchange,
                            404,
                            error(
                                    "History record not found, not returned yet, "
                                            + "or you are not an admin."
                            )
                    );
                    return;
                }

                sendJson(
                        exchange,
                        200,
                        message("Borrowing history deleted successfully.")
                );
            } else {
                boolean returned = borrowingService.markAsReturned(
                        borrowingId,
                        adminId
                );

                if (!returned) {
                    sendJson(
                            exchange,
                            404,
                            error(
                                    "Borrowing record not found or already returned."
                            )
                    );
                    return;
                }

                sendJson(
                        exchange,
                        200,
                        message("Book marked as returned successfully.")
                );
            }

            return;
        }

        // If we reach here, method is not supported
        sendJson(
                exchange,
                405,
                error("Method not allowed.")
        );

    } catch (IllegalArgumentException e) {
        sendJson(
                exchange,
                400,
                error(e.getMessage())
        );
    } catch (Exception e) {
        e.printStackTrace();

        sendJson(
                exchange,
                500,
                error("Server error: " + e.getMessage())
        );
    }
}

    private static boolean handleOptions(
            HttpExchange exchange
    ) throws IOException {

        addCorsHeaders(exchange);

        if ("OPTIONS".equalsIgnoreCase(
                exchange.getRequestMethod()
        )) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return true;
        }

        return false;
    }

    private static void addCorsHeaders(
            HttpExchange exchange
    ) {
        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Origin",
                "*"
        );

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Methods",
                "GET, POST, PUT, DELETE, OPTIONS"
        );

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Headers",
                "Content-Type"
        );
    }

    private static String getIdFromPath(
            String path,
            String basePath
    ) {
        String remaining = path.substring(basePath.length());

        if (remaining.isBlank() || "/".equals(remaining)) {
            return null;
        }

        String[] parts = remaining.split("/");

        if (parts.length >= 2 && !parts[1].isBlank()) {
            return parts[1];
        }

        return null;
    }

    private static String getUserIdFromBorrowingPath(
            String path
    ) {
        String[] parts = path.split("/");

        if (parts.length == 5
                && "api".equals(parts[1])
                && "borrowings".equals(parts[2])
                && "user".equals(parts[3])) {

            return parts[4];
        }

        return null;
    }

    private static void validateBook(Document book) {
        if (isBlank(book.getString("title"))) {
            throw new IllegalArgumentException(
                    "Book title is required."
            );
        }

        if (isBlank(book.getString("author"))) {
            throw new IllegalArgumentException(
                    "Author is required."
            );
        }

        if (isBlank(book.getString("category"))) {
            throw new IllegalArgumentException(
                    "Category is required."
            );
        }

        if (isBlank(book.getString("isbn"))) {
            throw new IllegalArgumentException(
                    "ISBN is required."
            );
        }

        Integer totalCopies = book.getInteger("totalCopies");

        if (totalCopies == null || totalCopies < 1) {
            throw new IllegalArgumentException(
                    "Total copies must be at least 1."
            );
        }
    }

    private static void validateAccount(Document account) {
        if (isBlank(account.getString("name"))) {
            throw new IllegalArgumentException(
                    "Account name is required."
            );
        }

        if (isBlank(account.getString("email"))) {
            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        String role = account.getString("role");

        if (!"admin".equals(role) && !"user".equals(role)) {
            throw new IllegalArgumentException(
                    "Role must be admin or user."
            );
        }

        String classification =
                account.getString("classification");

        boolean allowedClassification =
                "student".equals(classification)
                        || "visitor".equals(classification)
                        || "employee".equals(classification)
                        || "admin".equals(classification);

        if (!allowedClassification) {
            throw new IllegalArgumentException(
                    "Classification must be student, visitor, "
                            + "employee, or admin."
            );
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String readBody(
            HttpExchange exchange
    ) throws IOException {

        try (InputStream input =
                     exchange.getRequestBody()) {

            return new String(
                    input.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }
    }

    private static void sendJson(
            HttpExchange exchange,
            int status,
            String json
    ) throws IOException {

        addCorsHeaders(exchange);

        byte[] bytes = json.getBytes(
                StandardCharsets.UTF_8
        );

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(
                status,
                bytes.length
        );

        try (OutputStream output =
                     exchange.getResponseBody()) {

            output.write(bytes);
        }
    }

    private static String message(String message) {
        return "{\"message\":\""
                + escapeJson(message)
                + "\"}";
    }

    private static String error(String message) {
        return "{\"error\":\""
                + escapeJson(message)
                + "\"}";
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "Unknown error.";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }
}