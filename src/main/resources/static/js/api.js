/**
 * Wrapper xung quanh Fetch API tự động đính kèm JWT Bearer Token và xử lý HTTP 401 Unauthorized
 */
async function apiFetch(url, options = {}) {
    const token = localStorage.getItem("token");

    // Khởi tạo headers
    options.headers = options.headers || {};

    // Gắn Bearer Token nếu người dùng đã đăng nhập
    if (token) {
        options.headers["Authorization"] = "Bearer " + token;
    }

    // Tự động thêm Content-Type JSON nếu body không phải FormData
    if (options.body && !(options.body instanceof FormData) && !options.headers["Content-Type"]) {
        options.headers["Content-Type"] = "application/json";
    }

    try {
        const response = await fetch(url, options);

        // Nếu Token hết hạn hoặc không hợp lệ (HTTP 401) -> Tự động đăng xuất (trừ API login)
        if (response.status === 401 && !url.includes("/api/auth/login")) {
            localStorage.removeItem("token");
            localStorage.removeItem("user");
            window.location.href = "/login";
            return Promise.reject("Unauthorized");
        }

        // Xử lý đọc response JSON hoặc Text
        const contentType = response.headers.get("content-type");
        let data;
        if (contentType && contentType.includes("application/json")) {
            data = await response.json();
        } else {
            data = await response.text();
        }

        if (!response.ok) {
            const errorMessage = (data && data.message) ? data.message : "Đã có lỗi xảy ra (Status: " + response.status + ")";
            const err = new Error(errorMessage);
            if (data && data.errors) err.errors = data.errors;
            return Promise.reject(err);
        }

        return data;
    } catch (error) {
        console.error("API Fetch Error:", error);
        throw error;
    }
}

// Escape HTML chống Stored XSS khi render dữ liệu người dùng vào innerHTML
function escapeHtml(unsafe) {
    if (unsafe === null || unsafe === undefined) return "";
    return String(unsafe)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}

// Export ra window toàn cục
window.apiFetch = apiFetch;
window.escapeHtml = escapeHtml;
