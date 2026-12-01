(function () {
    const STORAGE_KEY = "studyhub-theme";
    const root = document.documentElement;

    function applyTheme(theme) {
        if (theme === "dark") {
            root.setAttribute("data-theme", "dark");
        } else {
            root.removeAttribute("data-theme");
        }
        const btn = document.getElementById("theme-toggle-btn");
        if (btn) {
            btn.textContent = theme === "dark" ? "☀️ Light" : "🌙 Dark";
            btn.setAttribute("aria-label", theme === "dark" ? "Switch to light mode" : "Switch to dark mode");
        }
    }

    const saved = localStorage.getItem(STORAGE_KEY) || "light";
    applyTheme(saved);

    document.addEventListener("DOMContentLoaded", function () {
        applyTheme(localStorage.getItem(STORAGE_KEY) || "light");
        const btn = document.getElementById("theme-toggle-btn");
        if (btn) {
            btn.addEventListener("click", function () {
                const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
                localStorage.setItem(STORAGE_KEY, next);
                applyTheme(next);
            });
        }
    });
})();
