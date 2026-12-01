document.addEventListener("DOMContentLoaded", () => {
    const user = window.authService.requireAuth(['ADMIN']);
    if (!user) return;
    const params = new URLSearchParams(window.location.search);
    const groupId = params.get("id");
    if (!groupId) { alert("Thiếu ID nhóm học"); return; }
    loadGroupDetail(groupId);
    loadStudents(groupId);
});

async function loadGroupDetail(groupId) {
    try {
        const g = await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}`);
        document.getElementById("groupTitle").textContent = `Nhóm: ${g.name || ''}`;
        document.getElementById("infoCourseName").textContent = g.courseName || '-';
        document.getElementById("infoTeacherName").textContent = g.teacherName || '-';
        document.getElementById("infoStatusCount").textContent = `${g.status || '-'} / ${g.studentCount != null ? g.studentCount : 0} HS`;
        document.getElementById("editGroupBtn").href = `/admin/group-form?id=${encodeURIComponent(groupId)}`;

        if (g.publicToken && g.tokenEnabled) {
            document.getElementById("publicLinkUrl").value = `${window.location.origin}/public/schedule/${g.publicToken}`;
        } else {
            document.getElementById("publicLinkUrl").value = "";
            document.getElementById("publicLinkUrl").placeholder = "Chưa có link (nhấn Tạo/Đổi link)";
        }
    } catch (e) { console.error("Lỗi tải chi tiết nhóm:", e); }
}

async function loadStudents(groupId) {
    const tbody = document.getElementById("studentTableBody");
    try {
        const data = await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}/students`);
        tbody.innerHTML = "";
        const students = data.content || data || [];
        if (students.length === 0) {
            tbody.innerHTML = `<tr><td colspan="6" class="px-6 py-8 text-center text-gray-500">Chưa có học sinh nào trong nhóm này.</td></tr>`;
            return;
        }
        const esc = window.escapeHtml;
        students.forEach((s, i) => {
            const sid = Number(s.studentId || s.id);
            const tr = document.createElement("tr");
            tr.className = "hover:bg-gray-50";
            tr.innerHTML = `
                <td class="px-6 py-4 text-sm text-gray-500">${i + 1}</td>
                <td class="px-6 py-4 text-sm font-medium text-gray-900">${esc(s.studentName || s.fullName || '-')}</td>
                <td class="px-6 py-4 text-sm text-gray-500">${esc(s.studentEmail || s.email || '-')}</td>
                <td class="px-6 py-4 text-sm text-gray-500">${esc(s.studentPhone || s.phone || '-')}</td>
                <td class="px-6 py-4 text-sm text-gray-500">${esc(s.joinDate || s.enrollDate || '-')}</td>
                <td class="px-6 py-4 text-right text-sm">
                    <button onclick="removeStudent(${sid})" class="text-red-600 hover:text-red-900">Xóa khỏi nhóm</button>
                </td>`;
            tbody.appendChild(tr);
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="6" class="px-6 py-8 text-center text-red-500">Lỗi tải danh sách HS.</td></tr>`;
    }
}

function copyPublicLink() {
    const input = document.getElementById("publicLinkUrl");
    input.select();
    navigator.clipboard.writeText(input.value).then(() => alert("Đã copy link!"));
}

async function regenerateLink() {
    const groupId = new URLSearchParams(window.location.search).get("id");
    if (!confirm("Tạo lại link mới? Link cũ sẽ không còn dùng được.")) return;
    try {
        await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}/public-link/regenerate`, { method: "POST" });
        loadGroupDetail(groupId);
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function revokeLink() {
    const groupId = new URLSearchParams(window.location.search).get("id");
    if (!confirm("Thu hồi link? Học sinh sẽ không thể tự đăng ký nữa.")) return;
    try {
        await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}/public-link/revoke`, { method: "PUT" });
        loadGroupDetail(groupId);
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function removeStudent(studentId) {
    const groupId = new URLSearchParams(window.location.search).get("id");
    if (!confirm("Xóa học sinh khỏi nhóm?")) return;
    try {
        await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}/students/${studentId}`, { method: "DELETE" });
        loadGroupDetail(groupId);
        loadStudents(groupId);
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function openAddStudentModal() {
    try {
        const res = await window.apiFetch('/api/admin/users?role=STUDENT&status=ACTIVE&size=100');
        const list = res.content || res || [];
        const sel = document.getElementById('selectStudentToAdd');
        sel.innerHTML = '';
        list.forEach(s => {
            const opt = document.createElement('option');
            opt.value = s.id;
            opt.textContent = `${s.fullName} (${s.username})`;
            sel.appendChild(opt);
        });
        document.getElementById('joinDateInput').value = new Date().toISOString().split('T')[0];
        document.getElementById('addStudentModal').classList.remove('hidden');
    } catch (e) {
        alert('Lỗi tải danh sách học sinh: ' + (e.message || e));
    }
}

function closeAddStudentModal() {
    document.getElementById('addStudentModal').classList.add('hidden');
}

async function confirmAddStudent() {
    const groupId = new URLSearchParams(window.location.search).get("id");
    const studentId = parseInt(document.getElementById('selectStudentToAdd').value, 10);
    const joinDate = document.getElementById('joinDateInput').value || null;
    if (!studentId) {
        alert('Vui lòng chọn học sinh');
        return;
    }
    try {
        await window.apiFetch(`/api/admin/groups/${encodeURIComponent(groupId)}/students`, {
            method: 'POST',
            body: JSON.stringify({ studentId, joinDate })
        });
        closeAddStudentModal();
        loadGroupDetail(groupId);
        loadStudents(groupId);
    } catch (e) {
        alert('Lỗi: ' + (e.message || e));
    }
}
