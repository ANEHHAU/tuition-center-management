document.addEventListener("DOMContentLoaded", () => {
    const user = window.authService.requireAuth(['ADMIN']);
    if (!user) return;
    loadDashboardStats();
    loadRevenueOverview();
    loadRecentActivities();
});

async function loadDashboardStats() {
    try {
        const res = await window.apiFetch('/api/admin/users?size=1');
        document.getElementById("statUsers").textContent = res.totalElements ?? '0';

        const resT = await window.apiFetch('/api/admin/users?role=TEACHER&size=1');
        document.getElementById("statTeachers").textContent = resT.totalElements ?? '0';

        const resS = await window.apiFetch('/api/admin/users?role=STUDENT&size=1');
        document.getElementById("statStudents").textContent = resS.totalElements ?? '0';

        const resC = await window.apiFetch('/api/admin/courses');
        document.getElementById("statCourses").textContent = Array.isArray(resC) ? resC.length : (resC.totalElements ?? '0');

        const resG = await window.apiFetch('/api/admin/groups');
        document.getElementById("statGroups").textContent = Array.isArray(resG) ? resG.length : (resG.totalElements ?? '0');
    } catch (e) {
        console.error("Lỗi tải thống kê", e);
    }
}

async function loadRevenueOverview() {
    const container = document.getElementById("revenueOverview");
    if (!container) return;
    const now = new Date();
    const fromDate = new Date(now.getTime() - 30 * 24 * 60 * 60 * 1000).toISOString().split('.')[0];
    const toDate = now.toISOString().split('.')[0];
    const fmt = v => v != null ? Number(v).toLocaleString('vi-VN') + ' đ' : '0 đ';
    const esc = window.escapeHtml;

    try {
        const [rev, debts] = await Promise.all([
            window.apiFetch(`/api/admin/invoices/reports/revenue?from=${encodeURIComponent(fromDate)}&to=${encodeURIComponent(toDate)}`),
            window.apiFetch(`/api/admin/invoices/reports/debt`)
        ]);
        const totalDebt = (debts || []).reduce((acc, d) => acc + Number(d.totalDebt || 0), 0);
        const topDebts = (debts || []).slice(0, 4);
        container.innerHTML = `
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div class="p-4 rounded-lg bg-green-50 border border-green-100">
                    <p class="text-xs text-green-700 font-medium uppercase">Thực thu 30 ngày qua</p>
                    <p class="text-2xl font-bold text-green-700 mt-1">${fmt(rev.totalRevenue || 0)}</p>
                </div>
                <div class="p-4 rounded-lg bg-red-50 border border-red-100">
                    <p class="text-xs text-red-700 font-medium uppercase">Tổng công nợ hiện tại</p>
                    <p class="text-2xl font-bold text-red-700 mt-1">${fmt(totalDebt)}</p>
                </div>
            </div>
            <div>
                <h4 class="text-xs font-semibold text-gray-500 uppercase mb-2">Học sinh còn công nợ</h4>
                ${topDebts.length === 0 ? '<p class="text-sm text-gray-400">Không có học sinh nào đang nợ.</p>' : `
                <ul class="divide-y divide-gray-100 text-sm">
                    ${topDebts.map(d => `<li class="py-1.5 flex justify-between"><span>${esc(d.studentName || '-')} (${Number(d.invoiceCount || 0)} HĐ)</span><span class="font-semibold text-red-600">${fmt(d.totalDebt)}</span></li>`).join('')}
                </ul>`}
            </div>
        `;
    } catch (e) {
        container.innerHTML = '<p class="text-sm text-red-500">Lỗi tải dữ liệu doanh thu.</p>';
    }
}

async function loadRecentActivities() {
    const container = document.getElementById("recentActivities");
    const esc = window.escapeHtml;
    try {
        const res = await window.apiFetch('/api/admin/audit-logs?size=10&page=0');
        if (!res.content || res.content.length === 0) {
            container.innerHTML = '<p class="text-sm text-gray-500 text-center mt-5">Không có hoạt động nào.</p>';
            return;
        }

        container.innerHTML = res.content.map(log => `
            <div class="mb-3 pb-3 border-b border-gray-100 last:border-0 last:mb-0 last:pb-0">
                <div class="flex justify-between items-start">
                    <p class="text-sm font-medium text-gray-800">${esc(log.performedByUsername || 'System')}</p>
                    <span class="text-xs text-gray-400">${esc(new Date(log.performedAt).toLocaleDateString('vi-VN'))}</span>
                </div>
                <p class="text-xs text-gray-600 mt-1">
                    <span class="font-semibold text-blue-600">${esc(log.action)}</span>
                    trên <span class="font-semibold">${esc(log.entityType)}</span>
                    (ID: ${esc(log.entityId || 'N/A')})
                </p>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = '<p class="text-sm text-red-500 text-center mt-5">Lỗi tải dữ liệu.</p>';
    }
}
