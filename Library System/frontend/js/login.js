// login.js
const loginForm = document.getElementById("loginForm");
const emailInput = document.getElementById("email");
const passwordInput = document.getElementById("password");

async function handleLogin(event) {
    event.preventDefault();

    const email = emailInput.value.trim().toLowerCase();
    const password = passwordInput.value;

    try {
        const response = await fetch(`${API_BASE_URL}/login`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({
                email,
                password
            })
        });

        const data = await response.json();

        if (!response.ok) {
            throw new Error(data.error || "Invalid email or password.");
        }

        const user = {
            ...data,
            id: data._id || data.id
        };

        sessionStorage.setItem(
            "libraryUser",
            JSON.stringify(user)
        );

        if (user.role === "admin") {
            window.location.href = "admin-dashboard.html";
        } else {
            window.location.href = "user-dashboard.html";
        }

    } catch (error) {
        console.error(error);
        showMessage(
            error.message || "Unable to sign in.",
            "error"
        );
    }
}

loginForm.addEventListener("submit", handleLogin);