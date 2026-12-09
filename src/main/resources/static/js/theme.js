(function () {
    const STORAGE_KEY = "studyhub-theme";
    const root = document.documentElement;

    function applyTheme(theme) {
        if (theme === "dark") {
            root.setAttribute("data-theme", "dark");
        } else {
            root.removeAttribute("data-theme");
        }
        const label = document.getElementById("theme-toggle-label");
        const btn = document.getElementById("theme-toggle-btn");
        if (label) {
            label.textContent = theme === "dark" ? "Light mode" : "Dark mode";
        }
        if (btn) {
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

        const sidebar = document.getElementById("app-sidebar");
        const backdrop = document.getElementById("sidebar-backdrop");
        const openBtn = document.getElementById("sidebar-open-btn");
        const closeBtn = document.getElementById("sidebar-close-btn");

        function setSidebarOpen(open) {
            if (!sidebar || !backdrop) return;
            sidebar.classList.toggle("open", open);
            backdrop.classList.toggle("open", open);
            document.body.classList.toggle("sidebar-open", open);
        }

        if (openBtn) openBtn.addEventListener("click", function () { setSidebarOpen(true); });
        if (closeBtn) closeBtn.addEventListener("click", function () { setSidebarOpen(false); });
        if (backdrop) backdrop.addEventListener("click", function () { setSidebarOpen(false); });

        document.addEventListener("keydown", function (e) {
            if (e.key === "Escape" && sidebar && sidebar.classList.contains("open")) {
                setSidebarOpen(false);
            }
        });

        window.addEventListener("resize", function () {
            if (window.innerWidth > 820 && sidebar && sidebar.classList.contains("open")) {
                setSidebarOpen(false);
            }
        });

        document.querySelectorAll("[data-copy-code]").forEach(function (copyBtn) {
            copyBtn.addEventListener("click", function () {
                const code = copyBtn.getAttribute("data-copy-code");
                if (!code || !navigator.clipboard) return;
                navigator.clipboard.writeText(code).then(function () {
                    const prev = copyBtn.textContent;
                    copyBtn.textContent = "Copied";
                    setTimeout(function () { copyBtn.textContent = prev; }, 1500);
                });
            });
        });
    });
})();
