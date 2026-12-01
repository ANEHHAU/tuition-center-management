let currentInvoice = null;
let invoiceId = null;

document.addEventListener("DOMContentLoaded", () => {
    const user = window.authService.requireAuth(['ADMIN']);
    if (!user) return;
    const params = new URLSearchParams(window.location.search);
    invoiceId = params.get("id");
    if (!invoiceId) {
        alert("Thiếu ID hóa đơn");
        return;
    }
    loadInvoiceDetail();
});

async function loadInvoiceDetail() {
    const esc = window.escapeHtml;
    const fmt = v => v != null ? Number(v).toLocaleString('vi-VN') + ' đ' : '0 đ';
    try {
        const [inv, payments] = await Promise.all([
            window.apiFetch(`/api/admin/invoices/${encodeURIComponent(invoiceId)}`),
            window.apiFetch(`/api/admin/invoices/${encodeURIComponent(invoiceId)}/payments`).catch(() => [])
        ]);
        currentInvoice = inv;

        document.getElementById("invoiceTitle").textContent = `Chi tiết Hóa đơn #${inv.id}`;
        document.getElementById("infoStudent").textContent = inv.studentName || '-';
        document.getElementById("infoMonthYear").textContent = `${inv.month}/${inv.year}` + (inv.teacherName ? ` (GV: ${inv.teacherName})` : '');
        document.getElementById("infoTotal").textContent = `${fmt(inv.totalAmount)} (Đã trả: ${fmt(inv.paidAmount)} | Còn: ${fmt(inv.remainingAmount)})`;
        document.getElementById("infoStatus").textContent = `${inv.status} / ${inv.invoiceStatus || 'DRAFT'}`;

        if (inv.invoiceStatus === 'FINALIZED') {
            const btnFin = document.getElementById("btnFinalize");
            const btnReg = document.getElementById("btnRegenerate");
            if (btnFin) btnFin.disabled = true;
            if (btnReg) btnReg.disabled = true;
        }

        const detailBody = document.getElementById("detailBody");
        if (!inv.details || inv.details.length === 0) {
            detailBody.innerHTML = `<tr><td colspan="4" class="px-6 py-4 text-center text-gray-500 text-sm">Không có chi tiết buổi học.</td></tr>`;
        } else {
            detailBody.innerHTML = inv.details.map(d => `
                <tr class="hover:bg-gray-50">
                    <td class="px-6 py-3 text-sm">${esc(d.sessionDate || '-')}</td>
                    <td class="px-6 py-3 text-sm">${esc(d.courseName || '-')}</td>
                    <td class="px-6 py-3 text-sm text-right">${fmt(d.price)}</td>
                    <td class="px-6 py-3 text-sm">${d.status === 'PRESENT' ? 'Có mặt (1)' : 'Vắng (0)'}</td>
                </tr>
            `).join('');
        }

        const paymentBody = document.getElementById("paymentBody");
        if (!payments || payments.length === 0) {
            paymentBody.innerHTML = `<tr><td colspan="4" class="px-6 py-4 text-center text-gray-500 text-sm">Chưa có giao dịch thanh toán nào.</td></tr>`;
        } else {
            paymentBody.innerHTML = payments.map(p => {
                const actions = p.status === 'PENDING'
                    ? `<button onclick="confirmPayment(${Number(p.id)})" class="ml-2 px-2 py-1 bg-green-600 text-white rounded text-xs">Xác nhận</button>
                       <button onclick="rejectPayment(${Number(p.id)})" class="ml-1 px-2 py-1 bg-red-600 text-white rounded text-xs">Từ chối</button>`
                    : `<span class="ml-2 text-xs font-semibold ${p.status === 'CONFIRMED' ? 'text-green-600' : 'text-red-600'}">[${esc(p.status)}]</span>`;
                return `
                <tr class="hover:bg-gray-50">
                    <td class="px-6 py-3 text-sm">${p.paidAt ? new Date(p.paidAt).toLocaleString('vi-VN') : '-'}</td>
                    <td class="px-6 py-3 text-sm text-right font-semibold">${fmt(p.amount)}</td>
                    <td class="px-6 py-3 text-sm">${esc(p.method)} ${actions}</td>
                    <td class="px-6 py-3 text-sm text-gray-600">${esc(p.note || '-')}</td>
                </tr>`;
            }).join('');
        }
    } catch (e) {
        alert("Lỗi tải hóa đơn: " + (e.message || e));
    }
}

async function finalizeInvoice() {
    if (!confirm("Chốt hóa đơn này (FINALIZED)? Sau khi chốt sẽ không thể tính lại hoặc sửa điểm danh trong kỳ.")) return;
    try {
        await window.apiFetch(`/api/admin/invoices/${encodeURIComponent(invoiceId)}/finalize`, { method: "POST" });
        alert("Đã chốt hóa đơn!");
        loadInvoiceDetail();
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function regenerateInvoice() {
    if (!confirm("Tính lại hóa đơn từ dữ liệu điểm danh hiện tại?")) return;
    try {
        await window.apiFetch(`/api/admin/invoices/${encodeURIComponent(invoiceId)}/regenerate`, { method: "POST" });
        alert("Đã tính lại hóa đơn!");
        loadInvoiceDetail();
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function openPaymentModal() {
    const remaining = currentInvoice ? (currentInvoice.remainingAmount || 0) : 0;
    const amountStr = prompt(`Nhập số tiền thanh toán (còn nợ: ${remaining} đ):`, String(remaining));
    if (!amountStr) return;
    const amount = parseFloat(amountStr);
    if (isNaN(amount) || amount <= 0) {
        alert("Số tiền không hợp lệ");
        return;
    }
    const method = prompt("Phương thức (CASH, BANK_TRANSFER, MOMO, OTHER):", "CASH") || "CASH";
    const note = prompt("Ghi chú:", "") || "";
    try {
        await window.apiFetch("/api/admin/invoices/payments", {
            method: "POST",
            body: JSON.stringify({ invoiceId: parseInt(invoiceId, 10), amount, method, note })
        });
        alert("Đã ghi nhận thanh toán!");
        loadInvoiceDetail();
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function confirmPayment(paymentId) {
    if (!confirm("Xác nhận giao dịch thanh toán này?")) return;
    try {
        await window.apiFetch(`/api/admin/invoices/payments/${paymentId}/confirm`, { method: "POST" });
        alert("Đã xác nhận thanh toán!");
        loadInvoiceDetail();
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}

async function rejectPayment(paymentId) {
    const reason = prompt("Nhập lý do từ chối:", "Chưa nhận được tiền");
    if (reason === null) return;
    try {
        await window.apiFetch(`/api/admin/invoices/payments/${paymentId}/reject`, {
            method: "POST",
            body: JSON.stringify({ reason })
        });
        alert("Đã từ chối thanh toán!");
        loadInvoiceDetail();
    } catch (e) { alert("Lỗi: " + (e.message || e)); }
}
