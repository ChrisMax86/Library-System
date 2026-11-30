// storage.js
const API_BASE_URL = "http://localhost:8081/api";
const MAX_BOOKS_PER_USER = 5;

function normalizeDocument(document) {
    if (!document) {
        return document;
    }

    return {
        ...document,
        id: document._id || document.id
    };
}

function normalizeDocuments(documents) {
    return documents.map(normalizeDocument);
}

async function request(endpoint, options = {}) {
    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        headers: {
            "Content-Type": "application/json",
            ...(options.headers || {})
        },
        ...options
    });

    const contentType = response.headers.get("content-type") || "";

    const data = contentType.includes("application/json")
        ? await response.json()
        : null;

    if (!response.ok) {
        throw new Error(data?.error || "Request failed.");
    }

    return data;
}

/* =========================
   BOOKS
========================= */

async function getBooks() {
    const books = await request("/books");
    return normalizeDocuments(books);
}

async function getBookById(bookId) {
    const book = await request(`/books/${bookId}`);
    return normalizeDocument(book);
}

async function createBook(book) {
    return request("/books", {
        method: "POST",
        body: JSON.stringify({
            title: book.title,
            author: book.author,
            category: book.category,
            isbn: book.isbn,
            totalCopies: Number(book.totalCopies)
        })
    });
}

async function updateBook(bookId, book) {
    return request(`/books/${bookId}`, {
        method: "PUT",
        body: JSON.stringify({
            title: book.title,
            author: book.author,
            category: book.category,
            isbn: book.isbn,
            totalCopies: Number(book.totalCopies)
        })
    });
}

async function deleteBookById(bookId) {
    return request(`/books/${bookId}`, {
        method: "DELETE"
    });
}

/* =========================
   ACCOUNTS
========================= */

async function getAccounts() {
    const accounts = await request("/accounts");
    return normalizeDocuments(accounts);
}

async function getAccountById(accountId) {
    const account = await request(`/accounts/${accountId}`);
    return normalizeDocument(account);
}

async function createAccount(account) {
    const payload = {
        name: account.name,
        email: account.email,
        role: account.role,
        classification: account.classification
    };

    if (account.password && account.password.trim() !== "") {
        payload.password = account.password;
    }

    return request("/accounts", {
        method: "POST",
        body: JSON.stringify(payload)
    });
}

async function updateAccount(accountId, account) {
    const payload = {
        name: account.name,
        email: account.email,
        role: account.role,
        classification: account.classification
    };

    if (account.password && account.password.trim() !== "") {
        payload.password = account.password;
    }

    return request(`/accounts/${accountId}`, {
        method: "PUT",
        body: JSON.stringify(payload)
    });
}

async function deleteAccountById(accountId) {
    return request(`/accounts/${accountId}`, {
        method: "DELETE"
    });
}

/* =========================
   BORROWED BOOKS
========================= */

async function getBorrowings() {
    const borrowings = await request("/borrowings");
    return normalizeDocuments(borrowings);
}

async function getBorrowingsByUser(userId) {
    const borrowings = await request(`/borrowings/user/${userId}`);
    return normalizeDocuments(borrowings);
}

async function borrowBookFromApi(userId, bookId) {
    return request("/borrowings", {
        method: "POST",
        body: JSON.stringify({
            userId,
            bookId
        })
    });
}

async function returnBookFromApi(borrowingId, adminId) {
    return request(`/borrowings/${borrowingId}`, {
        method: "DELETE",
        body: JSON.stringify({ adminId })
    });
}

async function deleteBorrowingHistory(borrowingId, adminId) {
    return request(`/borrowings/${borrowingId}`, {
        method: "DELETE",
        body: JSON.stringify({ adminId, permanent: true })
    });
}

function getLoggedInUser() {
    return JSON.parse(sessionStorage.getItem("libraryUser"));
}

function requireLogin() {
    const user = getLoggedInUser();

    if (!user) {
        window.location.href = "login.html";
        return null;
    }

    return user;
}

function logout() {
    sessionStorage.removeItem("libraryUser");
    window.location.href = "login.html";
}

/* =========================
   DISPLAY HELPERS
========================= */

function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function formatDate(date) {
    return new Date(date).toLocaleDateString("en-PH", {
        year: "numeric",
        month: "short",
        day: "numeric"
    });
}

function showMessage(message, type = "success") {
    const toast = document.getElementById("toast");

    if (!toast) {
        alert(message);
        return;
    }

    toast.textContent = message;
    toast.style.background =
        type === "error" ? "var(--danger)" : "var(--success)";

    toast.classList.add("show");

    setTimeout(() => {
        toast.classList.remove("show");
    }, 3000);
}

async function loginWithPassword(email, password) {
    return request("/login", {
        method: "POST",
        body: JSON.stringify({ email, password })
    });
}