// user-dashboard.js
const loggedInUser = requireLogin();

if (!loggedInUser) {
    throw new Error("No logged-in user.");
}

if (loggedInUser.role === "admin") {
    window.location.href = "admin-dashboard.html";
    throw new Error("Admin redirected.");
}

let books = [];
let borrowings = [];

document.getElementById("userName").textContent =
    loggedInUser.name;

document.getElementById("userClassification").textContent =
    loggedInUser.classification;

document.getElementById("userAvatar").textContent =
    loggedInUser.name.charAt(0).toUpperCase();

function getMyBorrowings() {
    return borrowings.filter(
        borrowing =>
            borrowing.userId === loggedInUser.id &&
            borrowing.status === "borrowed"
    );
}

async function refreshData() {
    try {
        const [bookData, borrowingData] = await Promise.all([
            getBooks(),
            getBorrowingsByUser(loggedInUser.id)
        ]);

        books = bookData;
        borrowings = borrowingData;

        renderStatistics();
        renderBooks();
        renderMyBooks();
    } catch (error) {
        console.error(error);

        showMessage(
            error.message || "Unable to load library data.",
            "error"
        );
    }
}

function renderStatistics() {
    const myBorrowings = getMyBorrowings();

    document.getElementById("availableBooks").textContent =
        books.reduce(
            (total, book) =>
                total + Number(book.availableCopies || 0),
            0
        );

    document.getElementById("myBorrowedCount").textContent =
        myBorrowings.length;

    document.getElementById("remainingLimit").textContent =
        Math.max(0, MAX_BOOKS_PER_USER - myBorrowings.length);
}

function renderBooks() {
    const search = document.getElementById("bookSearch")
        .value
        .toLowerCase()
        .trim();

    const filteredBooks = books.filter(book =>
        book.title.toLowerCase().includes(search) ||
        book.author.toLowerCase().includes(search) ||
        book.category.toLowerCase().includes(search) ||
        book.isbn.toLowerCase().includes(search)
    );

    const container = document.getElementById("booksGrid");

    if (filteredBooks.length === 0) {
        container.innerHTML = `
            <div class="empty">
                No books match your search.
            </div>
        `;
        return;
    }

    const myBorrowings = getMyBorrowings();
    const limitReached =
        myBorrowings.length >= MAX_BOOKS_PER_USER;

    container.innerHTML = filteredBooks.map(book => {
        const alreadyBorrowed = myBorrowings.some(
            borrowing => borrowing.bookId === book.id
        );

        const unavailable = Number(book.availableCopies) <= 0;

        return `
            <article class="book-card">
                <div class="cover">📖</div>

                <h4>${escapeHtml(book.title)}</h4>

                <p>
                    ${escapeHtml(book.author)}<br>
                    ${escapeHtml(book.category)}
                </p>

                <div class="book-card-footer">
                    <span class="badge ${
                        unavailable
                            ? "unavailable"
                            : "available"
                    }">
                        ${
                            unavailable
                                ? "Unavailable"
                                : `${book.availableCopies} available`
                        }
                    </span>

                    <button
                        class="btn"
                        onclick="borrowBook('${book.id}')"
                        ${
                            unavailable ||
                            alreadyBorrowed ||
                            limitReached
                                ? "disabled"
                                : ""
                        }>
                        ${
                            alreadyBorrowed
                                ? "Borrowed"
                                : unavailable
                                    ? "Unavailable"
                                    : limitReached
                                        ? "Limit Reached"
                                        : "Borrow"
                        }
                    </button>
                </div>
            </article>
        `;
    }).join("");
}

function renderMyBooks() {
    const table = document.getElementById("myBooksTable");
    const myBorrowings = getMyBorrowings();

    if (myBorrowings.length === 0) {
        table.innerHTML = `
            <tr>
                <td colspan="4" class="empty">
                    You have no borrowed books.
                </td>
            </tr>
        `;
        return;
    }

    table.innerHTML = myBorrowings.map(borrowing => {
        const book = books.find(
            item => item.id === borrowing.bookId
        );

        if (!book) {
            return "";
        }

        return `
            <tr>
                <td>
                    <strong>${escapeHtml(book.title)}</strong>
                </td>
                <td>${escapeHtml(book.author)}</td>
                <td>${formatDate(borrowing.borrowedAt)}</td>
                <td>
                    <span class="badge warning">
                        Awaiting Return
                    </span>
                </td>
            </tr>
        `;
    }).join("");
}

async function borrowBook(bookId) {
    const myBorrowings = getMyBorrowings();
    const book = books.find(item => item.id === bookId);

    if (myBorrowings.length >= MAX_BOOKS_PER_USER) {
        showMessage(
            "You reached the maximum limit of 5 books. Return books first.",
            "error"
        );
        return;
    }

    if (!book || Number(book.availableCopies) <= 0) {
        showMessage(
            "This book is not available.",
            "error"
        );
        return;
    }

    if (myBorrowings.some(
        borrowing => borrowing.bookId === bookId
    )) {
        showMessage(
            "You already borrowed this book.",
            "error"
        );
        return;
    }

    try {
        await borrowBookFromApi(loggedInUser.id, bookId);

        await refreshData();

        showMessage("Book borrowed successfully.");
    } catch (error) {
        console.error(error);

        showMessage(
            error.message || "Unable to borrow this book.",
            "error"
        );
    }
}

function goToTop() {
    window.scrollTo({
        top: 0,
        left: 0,
        behavior: "smooth"
    });
}

refreshData();