// admin-dashboard.js
const adminUser = requireLogin();

if (!adminUser) {
    throw new Error("No logged-in user.");
}

if (adminUser.role !== "admin") {
    window.location.href = "user-dashboard.html";
    throw new Error("Non-admin user redirected.");
}

let accounts = [];
let books = [];
let borrowings = [];

document.getElementById("adminName").textContent =
    adminUser.name || "Administrator";

async function refreshData() {
    try {
        const [bookData, accountData, borrowingData] = await Promise.all([
            getBooks(),
            getAccounts(),
            getBorrowings()
        ]);

        books = bookData;
        accounts = accountData;
        borrowings = borrowingData;

        updateStatistics();
        renderBooks();
        renderBorrowings();
        renderAccounts();
    } catch (error) {
        console.error(error);
        showMessage(
            error.message || "Unable to load data from the server.",
            "error"
        );
    }
}

function updateStatistics() {
    document.getElementById("totalBooks").textContent = books.length;

    document.getElementById("totalBorrowed").textContent =
        borrowings.length;

    document.getElementById("availableBooks").textContent =
        books.reduce(
            (total, book) => total + Number(book.availableCopies || 0),
            0
        );

    document.getElementById("totalUsers").textContent =
        accounts.filter(account => account.role === "user").length;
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

    const table = document.getElementById("booksTable");

    if (filteredBooks.length === 0) {
        table.innerHTML = `
            <tr>
                <td colspan="6" class="empty">No books found.</td>
            </tr>
        `;
        return;
    }

    table.innerHTML = filteredBooks.map(book => `
        <tr>
            <td>
                <strong>${escapeHtml(book.title)}</strong><br>
                <small>${escapeHtml(book.isbn)}</small>
            </td>
            <td>${escapeHtml(book.author)}</td>
            <td>${escapeHtml(book.category)}</td>
            <td>${book.availableCopies} / ${book.totalCopies}</td>
            <td>
                <span class="badge ${
                    book.availableCopies > 0
                        ? "available"
                        : "unavailable"
                }">
                    ${
                        book.availableCopies > 0
                            ? "Available"
                            : "Unavailable"
                    }
                </span>
            </td>
            <td>
                <button
                    class="btn secondary"
                    onclick="editBook('${book.id}')">
                    Edit
                </button>

                <button
                    class="btn danger"
                    onclick="deleteBook('${book.id}')">
                    Delete
                </button>
            </td>
        </tr>
    `).join("");
}

function renderBorrowings() {
    const search = document.getElementById("borrowSearch")
        .value
        .toLowerCase()
        .trim();

    const filteredBorrowings = borrowings.filter(borrowing => {
        const user = accounts.find(
            account => account.id === borrowing.userId
        );

        const book = books.find(
            item => item.id === borrowing.bookId
        );

        if (!user || !book) {
            return false;
        }

        return user.name.toLowerCase().includes(search) ||
            user.email.toLowerCase().includes(search) ||
            user.classification.toLowerCase().includes(search) ||
            book.title.toLowerCase().includes(search) ||
            book.isbn.toLowerCase().includes(search);
    });

    const table = document.getElementById("borrowingsTable");

    if (filteredBorrowings.length === 0) {
        table.innerHTML = `
            <tr>
                <td colspan="5" class="empty">
                    No active borrowing records.
                </td>
            </tr>
        `;
        return;
    }

    table.innerHTML = filteredBorrowings.map(borrowing => {
        const user = accounts.find(
            account => account.id === borrowing.userId
        );

        const book = books.find(
            item => item.id === borrowing.bookId
        );

        return `
            <tr>
                <td>
                    <strong>${escapeHtml(user.name)}</strong><br>
                    <small>${escapeHtml(user.email)}</small>
                </td>

                <td>
                    <span class="badge ${user.classification}">
                        ${escapeHtml(user.classification)}
                    </span>
                </td>

                <td>
                    <strong>${escapeHtml(book.title)}</strong><br>
                    <small>${escapeHtml(book.isbn)}</small>
                </td>

                <td>${formatDate(borrowing.borrowedAt)}</td>

                <td>
                    <button
                        class="btn success"
                        onclick="clearBorrowing('${borrowing.id}')">
                        Clear Return
                    </button>
                    <button
                        class="btn danger"
                        onclick="deleteBorrowing('${borrowing.id}')">
                        Delete
                    </button>
                </td>
            </tr>
        `;
    }).join("");
}

function renderAccounts() {
    const table = document.getElementById("accountsTable");

    if (accounts.length === 0) {
        table.innerHTML = `
            <tr>
                <td colspan="5" class="empty">
                    No accounts have been created.
                </td>
            </tr>
        `;
        return;
    }

    table.innerHTML = accounts.map(account => `
        <tr>
            <td>
                <strong>${escapeHtml(account.name)}</strong>
            </td>

            <td>${escapeHtml(account.email)}</td>

            <td>
                <span class="badge ${
                    account.role === "admin"
                        ? "employee"
                        : "student"
                }">
                    ${
                        account.role === "admin"
                            ? "Administrator"
                            : "User"
                    }
                </span>
            </td>

            <td>
                <span class="badge ${account.classification}">
                    ${escapeHtml(account.classification)}
                </span>
            </td>

            <td>
                <button
                    class="btn secondary"
                    onclick="editAccount('${account.id}')">
                    Edit
                </button>

                <button
                    class="btn danger"
                    onclick="deleteAccount('${account.id}')">
                    Delete
                </button>
            </td>
        </tr>
    `).join("");
}

function openBookModal(book = null) {
    document.getElementById("bookModal").classList.add("show");

    document.getElementById("modalTitle").textContent =
        book ? "Edit Book" : "Add Book";

    document.getElementById("bookId").value = book ? book.id : "";
    document.getElementById("bookTitle").value = book ? book.title : "";
    document.getElementById("bookAuthor").value = book ? book.author : "";
    document.getElementById("bookCategory").value =
        book ? book.category : "";
    document.getElementById("bookIsbn").value = book ? book.isbn : "";
    document.getElementById("bookCopies").value =
        book ? book.totalCopies : "";
}

function closeBookModal() {
    document.getElementById("bookModal").classList.remove("show");
}

function editBook(bookId) {
    const book = books.find(item => item.id === bookId);

    if (book) {
        openBookModal(book);
    }
}

async function deleteBook(bookId) {
    const hasBorrower = borrowings.some(
        borrowing => borrowing.bookId === bookId
    );

    if (hasBorrower) {
        showMessage(
            "You cannot delete a book with an active borrower.",
            "error"
        );
        return;
    }

    const book = books.find(item => item.id === bookId);

    if (!book) {
        return;
    }

    if (!confirm(`Are you sure you want to delete "${book.title}"?`)) {
        return;
    }

    try {
        await deleteBookById(bookId);
        await refreshData();

        showMessage("Book deleted successfully.");
    } catch (error) {
        console.error(error);
        showMessage(error.message, "error");
    }
}

document.getElementById("bookForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const id = document.getElementById("bookId").value;

        const book = {
            title: document.getElementById("bookTitle").value.trim(),
            author: document.getElementById("bookAuthor").value.trim(),
            category: document.getElementById("bookCategory").value.trim(),
            isbn: document.getElementById("bookIsbn").value.trim(),
            totalCopies: Number(
                document.getElementById("bookCopies").value
            )
        };

        try {
            if (id) {
                await updateBook(id, book);
                showMessage("Book updated successfully.");
            } else {
                await createBook(book);
                showMessage("Book added successfully.");
            }

            closeBookModal();
            await refreshData();
        } catch (error) {
            console.error(error);
            showMessage(error.message, "error");
        }
    }
);

async function clearBorrowing(borrowingId) {
    const borrowing = borrowings.find(
        item => item.id === borrowingId
    );

    if (!borrowing) {
        return;
    }

    const book = books.find(
        item => item.id === borrowing.bookId
    );

    if (!book) {
        showMessage("The book for this record was not found.", "error");
        return;
    }

    if (!confirm(`Mark "${book.title}" as returned?`)) {
        return;
    }

    try {
        await returnBookFromApi(borrowingId, adminUser.id);
        await refreshData();

        showMessage("Book marked as returned successfully.");
    } catch (error) {
        console.error(error);
        showMessage(error.message, "error");
    }
}

async function deleteBorrowing(borrowingId) {
    const borrowing = borrowings.find(item => item.id === borrowingId);
    if (!borrowing) return;

    const book = books.find(item => item.id === borrowing.bookId);
    const title = (book && book.title) || borrowing.bookTitle || "this book";

    if (!confirm(`Permanently delete the borrowing record for "${title}"?`)) {
        return;
    }

    try {
        await deleteBorrowingHistory(borrowingId, adminUser.id);
        await refreshData();
        showMessage("Borrowing record deleted successfully.");
    } catch (error) {
        console.error(error);
        showMessage(error.message || "Unable to delete record.", "error");
    }
}

function openAccountModal(account = null) {
    document.getElementById("accountModal").classList.add("show");

    document.getElementById("accountModalTitle").textContent =
        account ? "Edit Account" : "Add Account";

    document.getElementById("accountId").value =
        account ? account.id : "";

    document.getElementById("accountName").value =
        account ? account.name : "";

    document.getElementById("accountEmail").value =
        account ? account.email : "";

    document.getElementById("accountRole").value =
        account ? account.role : "user";

    document.getElementById("accountClassification").value =
        account ? account.classification : "student";

    document.getElementById("accountPassword").value = "";
}

function closeAccountModal() {
    document.getElementById("accountModal").classList.remove("show");
}

function editAccount(accountId) {
    const account = accounts.find(item => item.id === accountId);

    if (account) {
        openAccountModal(account);
        document.getElementById("accountPassword").value = "";
    }
}

async function deleteAccount(accountId) {
    if (accountId === adminUser.id) {
        showMessage(
            "You cannot delete the account currently logged in.",
            "error"
        );
        return;
    }

    const account = accounts.find(item => item.id === accountId);

    if (!account) {
        return;
    }

    if (account.role === "admin") {
        showMessage(
            "The Administrator account cannot be deleted.",
            "error"
        );
        return;
    }

    if (!confirm(`Delete the account for ${account.name}?`)) {
        return;
    }

    try {
        await deleteAccountById(accountId);
        await refreshData();

        showMessage("Account deleted successfully.");
    } catch (error) {
        console.error(error);
        showMessage(error.message, "error");
    }
}

document.getElementById("accountForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const id = document.getElementById("accountId").value;
        const password = document.getElementById("accountPassword").value;

        const account = {
            name: document.getElementById("accountName").value.trim(),
            email: document.getElementById("accountEmail")
                .value
                .trim()
                .toLowerCase(),
            role: document.getElementById("accountRole").value,
            classification:
                document.getElementById("accountClassification").value
        };

        if (password && password.trim() !== "") {
            account.password = password;
        }

        try {
            if (id) {
                await updateAccount(id, account);
                showMessage("Account updated successfully.");
            } else {
                await createAccount(account);
                showMessage("Account created successfully.");
            }

            closeAccountModal();
            await refreshData();
        } catch (error) {
            console.error(error);
            showMessage(error.message, "error");
        }
    }
);

function goToTop() {
    window.scrollTo({
        top: 0,
        left: 0,
        behavior: "smooth"
    });
}

refreshData();