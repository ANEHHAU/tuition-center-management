let currentTab = 'revenue';
let debtList = [];
let invoicesList = [];

document.addEventListener("DOMContentLoaded", () => {
    const user = window.authService.requireAuth(['ADMIN']);
    if (!user) return;
    loadReports();
});

async function loadReports() {
    const now = new Date();
    const from = new Date(now.getFullYear(), 0, 1).toISOString().split('.')[0];
    const to = new Date(now.getFullYear(), 11, 31, 23, 59, 59).toISOString().split('.')[0];

    try {
        const [revRes, debtRes, invRes] = await Promise.all([
            window.apiFetch(`/api/admin/invoices/reports/revenue?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
            window.apiFetch(`/api/admin/invoices/reports/debt`),
            window.apiFetch(`/api/admin/invoices`)
        ]);
        debtList = debtRes || [];
        invoicesList = invRes || [];

        const fmt = v => v != null ? Number(v).toLocaleString('vi-VN') + ' đ' : '0 đ';
        document.getElementById("summaryRevenue").textContent = fmt(revRes.totalRevenue || 0);
        const totalDebt = debtList.reduce((acc, d) => acc + Number(d.totalDebt || 0), 0);
        document.getElementById("summaryDebt").textContent = fmt(totalDebt);
        document.getElementById("summaryDebtCount").textContent = debtList.length;

        renderTab();
    } catch (e) {
        document.getElementById("reportContainer").innerHTML = `<p class="text-red-500 text-sm">Lỗi tải báo cáo: ${window.escapeHtml(e.message || e)}</p>`;
    }
}

function switchTab(tab) {
    currentTab = tab;
    document.querySelectorAll('.report-tab').forEach(btn => {
        btn.classList.remove('border-blue-500', 'text-blue-600');
        btn.classList.add('border-transparent', 'text-gray-500');
    });
    const active = document.getElementById(`tab-${tab}`);
    if (active) {
        active.classList.remove('border-transparent', 'text-gray-500');
        active.classList.add('border-blue-500', 'text-blue-600');
    }
    renderTab();
}

function renderTab() {
    const container = document.getElementById("reportContainer");
    const esc = window.escapeHtml;
    const fmt = v => v != null ? Number(v).toLocaleString('vi-VN') + ' đ' : '0 đ';

    if (currentTab === 'debt') {
        if (debtList.length === 0) {
            container.innerHTML = `<p class="text-gray-500 text-sm text-center py-8">Không có học sinh nào đang nợ học phí.</p>`;
            return;
        }
        container.innerHTML = `
            <div class="overflow-x-auto">
                <table class="min-w-full divide-y divide-gray-200 text-sm">
                    <thead class="bg-gray-50">
                        <tr>
                            <th class="px-4 py-3 text-left font-medium text-gray-500">Học sinh</th>
                            <th class="px-4 py-3 text-left font-medium text-gray-500">Kỳ nợ cũ nhất</th>
                            <th class="px-4 py-3 text-center font-medium text-gray-500">Số HĐ nợ</th>
                            <th class="px-4 py-3 text-right font-medium text-gray-500">Tổng công nợ</th>
                        </tr>
                    </thead>
                    <tbody class="divide-y divide-gray-200">
                        ${debtList.map(d => `
                            <tr class="hover:bg-gray-50">
                                <td class="px-4 py-3 font-medium text-gray-900">${esc(d.studentName || '-')}</td>
                                <td class="px-4 py-3 text-gray-600">${esc(d.oldestUnpaidMonth || '-')}</td>
                                <td class="px-4 py-3 text-center">${Number(d.invoiceCount || 0)}</td>
                                <td class="px-4 py-3 text-right font-bold text-red-600">${fmt(d.totalDebt)}</td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>`;
        return;
    }

    if (currentTab === 'teachers') {
        const byTeacher = {};
        invoicesList.forEach(inv => {
            const key = inv.teacherName || 'Chưa gán GV';
            if (!byTeacher[key]) byTeacher[key] = { total: 0, paid: 0, count: 0 };
            byTeacher[key].total += Number(inv.totalAmount || 0);
            byTeacher[key].paid += Number(inv.paidAmount || 0);
            byTeacher[key].count += 1;
        });
        const rows = Object.entries(byTeacher);
        if (rows.length === 0) {
            container.innerHTML = `<p class="text-gray-500 text-sm text-center py-8">Chưa có dữ liệu hóa đơn.</p>`;
            return;
        }
        container.innerHTML = `
            <div class="overflow-x-auto">
                <table class="min-w-full divide-y divide-gray-200 text-sm">
                    <thead class="bg-gray-50">
                        <tr>
                            <th class="px-4 py-3 text-left font-medium text-gray-500">Giáo viên</th>
                            <th class="px-4 py-3 text-center font-medium text-gray-500">Số hóa đơn</th>
                            <th class="px-4 py-3 text-right font-medium text-gray-500">Tổng phải thu</th>
                            <th class="px-4 py-3 text-right font-medium text-gray-500">Đã thực thu</th>
                        </tr>
                    </thead>
                    <tbody class="divide-y divide-gray-200">
                        ${rows.map(([name, stat]) => `
                            <tr class="hover:bg-gray-50">
                                <td class="px-4 py-3 font-medium text-gray-900">${esc(name)}</td>
                                <td class="px-4 py-3 text-center">${stat.count}</td>
                                <td class="px-4 py-3 text-right">${fmt(stat.total)}</td>
                                <td class="px-4 py-3 text-right font-bold text-green-600">${fmt(stat.paid)}</td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>`;
        return;
    }

    // Default tab: revenue breakdown by month
    const byMonth = {};
    invoicesList.forEach(inv => {
        const key = `${inv.month}/${inv.year}`;
        if (!byMonth[key]) byMonth[key] = { total: 0, paid: 0, debt: 0, count: 0 };
        byMonth[key].total += Number(inv.totalAmount || 0);
        byMonth[key].paid += Number(inv.paidAmount || 0);
        byMonth[key].debt += Number(inv.remainingAmount || 0);
        byMonth[key].count += 1;
    });
    const mRows = Object.entries(byMonth);
    if (mRows.length === 0) {
        container.innerHTML = `<p class="text-gray-500 text-sm text-center py-8">Chưa có dữ liệu doanh thu.</p>`;
        return;
    }
    container.innerHTML = `
        <div class="overflow-x-auto">
            <table class="min-w-full divide-y divide-gray-200 text-sm">
                <thead class="bg-gray-50">
                    <tr>
                        <th class="px-4 py-3 text-left font-medium text-gray-500">Kỳ (Tháng/Năm)</th>
                        <th class="px-4 py-3 text-center font-medium text-gray-500">Số hóa đơn</th>
                        <th class="px-4 py-3 text-right font-medium text-gray-500">Tổng học phí</th>
                        <th class="px-4 py-3 text-right font-medium text-gray-500">Đã thu</th>
                        <th class="px-4 py-3 text-right font-medium text-gray-500">Còn nợ</th>
                    </tr>
                </thead>
                <tbody class="divide-y divide-gray-200">
                    ${mRows.map(([period, st]) => `
                        <tr class="hover:bg-gray-50">
                            <td class="px-4 py-3 font-medium text-gray-900">Tháng ${esc(period)}</td>
                            <td class="px-4 py-3 text-center">${st.count}</td>
                            <td class="px-4 py-3 text-right">${fmt(st.total)}</td>
                            <td class="px-4 py-3 text-right font-bold text-green-600">${fmt(st.paid)}</td>
                            <td class="px-4 py-3 text-right font-semibold text-red-600">${fmt(st.debt)}</td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        </div>`;
}

function exportReportCsv() {
    const rows = [['ID', 'Học sinh', 'Giáo viên', 'Tháng/Năm', 'Tổng tiền', 'Đã trả', 'Còn nợ', 'Trạng thái']];
    invoicesList.forEach(i => {
        rows.push([i.id, i.studentName, i.teacherName || '', `${i.month}/${i.year}`, i.totalAmount, i.paidAmount, i.remainingAmount, i.status]);
    });
    const csv = rows.map(r => r.map(v => `"${String(v ?? '').replace(/"/g, '""')}"`).join(',')).join('\n');
    const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `bao_cao_admin.csv`;
    a.click();
}
