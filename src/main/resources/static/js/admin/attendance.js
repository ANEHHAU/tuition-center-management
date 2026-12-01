let sessionId = null;
let attendanceData = [];

document.addEventListener("DOMContentLoaded", () => {
    const user = window.authService.requireAuth(['ADMIN']);
    if (!user) return;
    const params = new URLSearchParams(window.location.search);
    sessionId = params.get("sessionId");
    if (!sessionId) {
        const tbody = document.getElementById("tableBody");
        if (tbody) tbody.innerHTML = `<tr><td colspan="6" class="px-6 py-8 text-center text-gray-500">Vui lòng chọn buổi học từ trang <a href="/admin/sessions" class="text-blue-600 underline">Danh sách buổi học</a>.</td></tr>`;
        return;
    }
    loadSessionInfo();
    loadAttendance();
});

async function loadSessionInfo() {
    try {
        const s = await window.apiFetch(`/api/admin/sessions/${encodeURIComponent(sessionId)}`);
        document.getElementById("infoGroup").textContent = s.groupName || '-';
        document.getElementById("infoDate").textContent = s.date || '-';
        document.getElementById("infoTime").textContent = `${s.startTime || ''} - ${s.endTime || ''}`;
        document.getElementById("infoRoom").textContent = s.room || '-';
    } catch (e) { console.error("Lỗi tải thông tin session:", e); }
}

async function loadAttendance() {
    const tbody = document.getElementById("tableBody");
    try {
        const data = await window.apiFetch(`/api/admin/attendance?sessionId=${encodeURIComponent(sessionId)}`);
        attendanceData = Array.isArray(data) ? data : (data.items || data.content || []);
        tbody.innerHTML = "";
        if (attendanceData.length === 0) {
            tbody.innerHTML = `<tr><td colspan="6" class="px-6 py-8 text-center text-gray-500">Chưa có học sinh nào trong nhóm của buổi học này.</td></tr>`;
            return;
        }
        const esc = window.escapeHtml;
        attendanceData.forEach((a, i) => {
            const tr = document.createElement("tr");
            tr.className = "hover:bg-gray-50";
            const price = a.priceSnapshot != null ? Number(a.priceSnapshot).toLocaleString('vi-VN') + ' đ' : '-';
            const st = a.status === 'ABSENT' ? 'ABSENT' : 'PRESENT';
            tr.innerHTML = `
                <td class="px-6 py-4 text-sm text-gray-500">${i + 1}</td>
                <td class="px-6 py-4 text-sm font-medium text-gray-900">${esc(a.studentName || '-')}</td>
                <td class="px-6 py-4 text-sm text-gray-500">${esc(a.studentEmail || '-')}</td>
                <td class="px-6 py-4">
                    <select data-student-id="${Number(a.studentId)}" class="attendance-status border border-gray-300 rounded-md py-1 px-2 text-sm">
                        <option value="PRESENT" ${st === 'PRESENT' ? 'selected' : ''}>Có mặt (1)</option>
                        <option value="ABSENT" ${st === 'ABSENT' ? 'selected' : ''}>Vắng (0)</option>
                    </select>
                </td>
                <td class="px-6 py-4 text-sm text-gray-700">${esc(price)}</td>
                <td class="px-6 py-4">
                    <input type="text" data-student-id="${Number(a.studentId)}" class="attendance-note border border-gray-300 rounded-md py-1 px-2 text-sm w-full" value="${esc(a.note || '')}" placeholder="Ghi chú...">
                </td>`;
            tbody.appendChild(tr);
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="6" class="px-6 py-8 text-center text-red-500">Lỗi tải điểm danh: ${window.escapeHtml(e.message || e)}</td></tr>`;
    }
}

function markAllPresent() {
    document.querySelectorAll(".attendance-status").forEach(sel => {
        sel.value = "PRESENT";
    });
}

async function saveAttendance() {
    const selects = document.querySelectorAll(".attendance-status");
    const items = [];
    selects.forEach(sel => {
        const studentId = parseInt(sel.getAttribute("data-student-id"), 10);
        const noteInput = document.querySelector(`.attendance-note[data-student-id="${studentId}"]`);
        items.push({
            studentId,
            status: sel.value,
            note: noteInput ? noteInput.value : ''
        });
    });
    if (items.length === 0) {
        alert("Không có học sinh nào để lưu điểm danh.");
        return;
    }
    try {
        await window.apiFetch(`/api/admin/attendance?sessionId=${encodeURIComponent(sessionId)}`, {
            method: "POST",
            body: JSON.stringify({ items })
        });
        alert("Đã lưu điểm danh thành công!");
        loadAttendance();
    } catch (e) {
        alert("Lỗi lưu: " + (e.message || e));
    }
}
