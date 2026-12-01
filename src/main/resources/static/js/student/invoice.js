const currencyFmt = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

function formatInvoiceStatus(status) {
    const map = {
        UNPAID: '<span class="px-2 py-1 text-xs rounded-full bg-red-100 text-red-700 font-medium">Chưa thanh toán</span>',
        PARTIAL: '<span class="px-2 py-1 text-xs rounded-full bg-yellow-100 text-yellow-700 font-medium">Thanh toán một phần</span>',
        PAID: '<span class="px-2 py-1 text-xs rounded-full bg-green-100 text-green-700 font-medium">Đã thanh toán</span>',
        OVERDUE: '<span class="px-2 py-1 text-xs rounded-full bg-red-200 text-red-800 font-bold">Quá hạn</span>',
    };
    return map[status] || `<span>${window.escapeHtml(status || '')}</span>`;
}

function formatAttStatus(status) {
    const map = {
        PRESENT: '<span class="text-xs text-green-600 font-medium">✓ Có mặt (1)</span>',
        ABSENT: '<span class="text-xs text-red-600 font-medium">✗ Vắng (0)</span>',
    };
    return map[status] || window.escapeHtml(status || '');
}

function renderInvoiceTable(response) {
    const tbody = document.getElementById('invoiceTableBody');
    if (!tbody) return;
    const list = (response && response.content) ? response.content : [];
    if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="px-4 py-10 text-center text-gray-500"><i class="fas fa-box-open text-3xl mb-2 text-gray-300 block"></i>Chưa có hóa đơn nào</td></tr>`;
        return;
    }
    const esc = window.escapeHtml;
    tbody.innerHTML = list.map(item => {
        const remaining = item.remainingAmount || 0;
        return `
        <tr class="hover:bg-gray-50 transition-colors">
            <td class="px-4 py-3 font-medium text-gray-800">
                Tháng ${esc(item.month)}/${esc(item.year)}
                ${item.teacherName ? `<div class="text-xs text-gray-500">GV: ${esc(item.teacherName)}</div>` : ''}
            </td>
            <td class="px-4 py-3 text-gray-700">${currencyFmt.format(item.totalAmount || 0)}</td>
            <td class="px-4 py-3 text-green-600 font-medium">${currencyFmt.format(item.paidAmount || 0)}</td>
            <td class="px-4 py-3 ${remaining > 0 ? 'text-red-600 font-bold' : 'text-gray-400'}">${currencyFmt.format(remaining)}</td>
            <td class="px-4 py-3">${formatInvoiceStatus(item.status)}</td>
            <td class="px-4 py-3 text-right">
                <a href="/student/invoice-detail?id=${encodeURIComponent(item.id)}" class="text-blue-600 hover:text-blue-900 px-3 py-1 bg-blue-50 hover:bg-blue-100 rounded transition-colors text-sm font-medium">
                    Chi tiết
                </a>
            </td>
        </tr>`;
    }).join('');
}

let currentInvoiceId = null;

document.addEventListener('DOMContentLoaded', async () => {
    const user = window.authService.requireAuth(['STUDENT']);
    if (!user) return;

    // Invoice List Page
    if (document.getElementById('invoiceTableBody')) {
        const currentYear = new Date().getFullYear();
        const yearSelect = document.getElementById('filterYear');
        for (let y = currentYear; y >= currentYear - 3; y--) {
            yearSelect.innerHTML += `<option value="${y}">${y}</option>`;
        }

        window.ListHelper.init('/api/student/invoices', renderInvoiceTable, 'month', 'desc', 'invoiceTableBody');

        try {
            const debt = await window.apiFetch('/api/student/invoices/current-debt');
            if (debt.totalDebt > 0) {
                document.getElementById('debtCard').classList.remove('hidden');
                document.getElementById('totalDebtAmount').textContent = currencyFmt.format(debt.totalDebt);
            } else {
                document.getElementById('noDebtCard').classList.remove('hidden');
            }
        } catch (e) { console.error(e); }
    }

    // Invoice Detail Page
    if (document.getElementById('invoiceHeader')) {
        const params = new URLSearchParams(window.location.search);
        currentInvoiceId = params.get('id');
        if (!currentInvoiceId) return;

        try {
            const [inv, payments] = await Promise.all([
                window.apiFetch(`/api/student/invoices/${encodeURIComponent(currentInvoiceId)}`),
                window.apiFetch(`/api/student/invoices/${encodeURIComponent(currentInvoiceId)}/payments`).catch(() => [])
            ]);

            const esc = window.escapeHtml;
            document.getElementById('invoiceHeader').innerHTML = `
                <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
                    <div><p class="text-xs text-gray-500 uppercase font-medium">Tháng</p><p class="text-2xl font-bold text-gray-800">${esc(inv.month)}/${esc(inv.year)}</p>${inv.teacherName ? `<p class="text-xs text-gray-500 mt-1">GV: ${esc(inv.teacherName)}</p>` : ''}</div>
                    <div><p class="text-xs text-gray-500 uppercase font-medium">Tổng tiền</p><p class="text-2xl font-bold text-blue-600">${currencyFmt.format(inv.totalAmount || 0)}</p></div>
                    <div><p class="text-xs text-gray-500 uppercase font-medium">Đã trả</p><p class="text-2xl font-bold text-green-600">${currencyFmt.format(inv.paidAmount || 0)}</p></div>
                    <div><p class="text-xs text-gray-500 uppercase font-medium">Còn nợ</p><p class="text-2xl font-bold ${(inv.remainingAmount || 0) > 0 ? 'text-red-600' : 'text-gray-400'}">${currencyFmt.format(inv.remainingAmount || 0)}</p></div>
                </div>
                <div class="mt-4 pt-4 border-t border-gray-100">
                    ${formatInvoiceStatus(inv.status)}
                </div>`;

            const tbody = document.getElementById('breakdownTableBody');
            if (inv.details && inv.details.length > 0) {
                tbody.innerHTML = inv.details.map(d => `
                    <tr class="hover:bg-gray-50">
                        <td class="px-4 py-3">${esc(d.sessionDate || '—')}</td>
                        <td class="px-4 py-3 text-gray-600">${esc(d.courseName || '—')}</td>
                        <td class="px-4 py-3">${d.status ? formatAttStatus(d.status) : '—'}</td>
                        <td class="px-4 py-3 text-right font-medium">${currencyFmt.format(d.price || 0)}</td>
                    </tr>`).join('');
            } else {
                tbody.innerHTML = `<tr><td colspan="4" class="px-4 py-6 text-center text-gray-400">Không có chi tiết</td></tr>`;
            }

            const payDiv = document.getElementById('paymentHistory');
            if (payments && payments.length > 0) {
                payDiv.innerHTML = `<div class="space-y-3">${payments.map(p => {
                    const isPending = p.status === 'PENDING';
                    const isRejected = p.status === 'REJECTED';
                    const bgCls = isPending ? 'bg-yellow-50 border-yellow-200' : isRejected ? 'bg-red-50 border-red-200' : 'bg-green-50 border-green-100';
                    const txtCls = isPending ? 'text-yellow-700' : isRejected ? 'text-red-700' : 'text-green-700';
                    const badge = isPending ? 'Chờ GV xác nhận' : isRejected ? 'Bị từ chối' : 'Đã xác nhận';
                    return `
                    <div class="flex items-center justify-between p-3 ${bgCls} border rounded-lg">
                        <div>
                            <p class="font-bold ${txtCls}">${currencyFmt.format(p.amount || 0)} <span class="text-xs font-normal">(${badge})</span></p>
                            <p class="text-xs text-gray-500">${esc(p.method)} • ${new Date(p.paidAt).toLocaleDateString('vi-VN')} • ${esc(p.note || '')}</p>
                        </div>
                        <i class="fas ${isPending ? 'fa-clock text-yellow-500' : isRejected ? 'fa-times-circle text-red-500' : 'fa-check-circle text-green-500'} text-xl"></i>
                    </div>`;
                }).join('')}</div>`;
            }

            if (inv.status !== 'PAID' && (inv.remainingAmount || 0) > 0) {
                document.getElementById('notifySection').classList.remove('hidden');
                document.getElementById('notifyAmount').value = inv.remainingAmount || 0;
            }
        } catch (e) {
            document.getElementById('invoiceHeader').innerHTML = `<p class="text-red-500">Không tải được hóa đơn: ${window.escapeHtml(e.message || e)}</p>`;
        }
    }
});

async function submitNotifyPayment() {
    const amount = document.getElementById('notifyAmount').value;
    const method = document.getElementById('notifyMethod').value;
    const note = document.getElementById('notifyNote').value;

    if (!amount || parseFloat(amount) <= 0) {
        alert('Vui lòng nhập số tiền hợp lệ');
        return;
    }

    try {
        await window.apiFetch(`/api/student/invoices/${encodeURIComponent(currentInvoiceId)}/notify-payment`, {
            method: 'POST',
            body: JSON.stringify({ amount: parseFloat(amount), method, note })
        });
        alert('Đã gửi thông báo thanh toán! Giáo viên sẽ xác nhận sớm.');
        location.reload();
    } catch (e) {
        alert('Lỗi: ' + (e.message || e));
    }
}
