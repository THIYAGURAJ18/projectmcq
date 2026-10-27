// Base URL for backend API endpoints
const BASE_URL = "http://localhost:8080/api";

const Auth = {
    STORAGE_KEY: "mcq_current_user",

    getUser() {
        try {
            const raw = localStorage.getItem(this.STORAGE_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch (e) {
            console.error("Error reading current user:", e);
            return null;
        }
    },

    setUser(user) {
        if (!user) {
            localStorage.removeItem(this.STORAGE_KEY);
        } else {
            localStorage.setItem(this.STORAGE_KEY, JSON.stringify(user));
            // Keep mcq_student_name in sync for existing code
            if (user.name) {
                localStorage.setItem("mcq_student_name", user.name);
            }
        }
    },

    logout() {
        localStorage.removeItem(this.STORAGE_KEY);
        localStorage.removeItem("mcq_student_name");
        localStorage.removeItem("mcq_session_id");
        window.location.href = "login.html";
    },

    requireAuth(redirectTo = "login.html") {
        const user = this.getUser();
        if (!user) {
            const current = encodeURIComponent(window.location.pathname.split('/').pop() || 'index.html');
            window.location.href = `${redirectTo}?redirect=${current}`;
            return null;
        }
        return user;
    },

    async register(name, username, email, password) {
        const response = await fetch(`${BASE_URL}/auth/register`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ name, username, email, password })
        });
        const data = await response.json();
        if (!response.ok) {
            throw new Error(data.message || "Registration failed");
        }
        this.setUser(data);
        return data;
    },

    async login(usernameOrEmail, password) {
        const response = await fetch(`${BASE_URL}/auth/login`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ usernameOrEmail, password })
        });
        const data = await response.json();
        if (!response.ok) {
            throw new Error(data.message || "Login failed");
        }
        this.setUser(data);
        return data;
    },

    async getAnalytics(identifier) {
        const id = identifier || (this.getUser() ? this.getUser().username : "Student");
        const response = await fetch(`${BASE_URL}/student/${encodeURIComponent(id)}/analytics`);
        if (!response.ok) {
            throw new Error(`Failed to load student analytics (HTTP ${response.status})`);
        }
        return await response.json();
    }
};

window.BASE_URL = BASE_URL;
window.Auth = Auth;
