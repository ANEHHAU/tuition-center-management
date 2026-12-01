document.addEventListener('DOMContentLoaded', () => {
    const user = window.authService.requireAuth(['STUDENT']);
    if (!user) return;
    loadStats();
    loadTodaySessions();
    loadUpcomingSessions();
});

async function loadStats() {
    try {
        const res = await window.apiFetch('/api/student/dashboard/stats');
        document.getElementById('totalCourses').textContent = res.totalCourses ?? 0;
        document.getElementById('totalGroups').textContent = res.totalGroups ?? 0;
        document.getElementById('totalSessions').textContent = res.totalSessionsAttended ?? 0;
        document.getElementById('unreadInvoices').textContent = res.unreadInvoices ?? 0;

        if (res.currentDebt > 0) {
            document.getElementById('debtAlert').classList.remove('hidden');
            document.getElementById('currentDebtAmount').textContent =
                new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(res.currentDebt);
        }
    } catch (error) {
        console.error('Error loading stats', error);
    }
}

async function loadTodaySessions() {
    const container = document.getElementById('todaySessions');
    try {
        const sessions = await window.apiFetch('/api/student/dashboard/today-sessions');
        if (!sessions || sessions.length === 0) {
            container.innerHTML = `<div class="text-center p-6 text-gray-500 bg-gray-50 rounded-lg border border-dashed border-gray-200">
                <i class="fas fa-bed text-3xl mb-2 text-gray-400"></i>
                <p>Hôm nay bạn không có lịch học nào.</p>
            </div>`;
            return;
        }

        const esc = window.escapeHtml;
        container.innerHTML = sessions.map(s => `
            <div class="flex items-start p-4 border border-gray-100 rounded-lg hover:bg-blue-50 transition-colors">
                <div class="flex-shrink-0 w-16 h-16 bg-blue-100 text-blue-600 rounded-lg flex flex-col items-center justify-center font-bold">
                    <span class="text-lg">${esc((s.startTime || '').substring(0, 5))}</span>
                </div>
                <div class="ml-4 flex-1">
                    <h4 class="font-bold text-gray-800">${esc(s.groupName || '')}</h4>
                    <p class="text-sm text-gray-600"><i class="fas fa-book mr-1"></i> ${esc(s.courseName || '')}</p>
                    <div class="mt-2 flex items-center text-xs text-gray-500 space-x-4">
                        <span><i class="fas fa-map-marker-alt mr-1"></i> Phòng: ${esc(s.room || 'Chưa xếp')}</span>
                        <span><i class="fas fa-chalkboard-teacher mr-1"></i> GV: ${esc(s.teacherName || '')}</span>
                    </div>
                </div>
            </div>
        `).join('');
    } catch (error) {
        container.innerHTML = '<p class="text-red-500 text-sm">Lỗi tải dữ liệu</p>';
    }
}

async function loadUpcomingSessions() {
    const container = document.getElementById('upcomingSessions');
    try {
        const sessions = await window.apiFetch('/api/student/dashboard/upcoming-sessions?days=7');
        if (!sessions || sessions.length === 0) {
            container.innerHTML = `<div class="text-center p-6 text-gray-500 bg-gray-50 rounded-lg border border-dashed border-gray-200">
                <p>Không có lịch học nào trong 7 ngày tới.</p>
            </div>`;
            return;
        }

        const esc = window.escapeHtml;
        container.innerHTML = sessions.map(s => {
            const dateObj = new Date(s.date);
            const dateStr = dateObj.toLocaleDateString('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' });
            return `
            <div class="flex items-center justify-between p-3 border-b border-gray-100 last:border-0 hover:bg-gray-50">
                <div class="flex items-center">
                    <div class="w-12 h-12 bg-indigo-50 text-indigo-600 rounded flex flex-col items-center justify-center mr-3">
                        <span class="text-xs font-medium uppercase">${esc(dateStr.split(',')[0])}</span>
                        <span class="font-bold">${esc(dateStr.split(' ')[1] || dateStr.split(', ')[1] || '')}</span>
                    </div>
                    <div>
                        <p class="font-bold text-gray-800 text-sm">${esc(s.groupName || '')}</p>
                        <p class="text-xs text-gray-500">${esc((s.startTime || '').substring(0, 5))} - ${esc((s.endTime || '').substring(0, 5))} | P.${esc(s.room || '??')}</p>
                    </div>
                </div>
                <a href="/student/session-detail?id=${encodeURIComponent(s.id)}" class="text-indigo-500 hover:text-indigo-700 p-2 rounded-full hover:bg-indigo-50 transition-colors">
                    <i class="fas fa-chevron-right"></i>
                </a>
            </div>
        `}).join('');
    } catch (error) {
        container.innerHTML = '<p class="text-red-500 text-sm">Lỗi tải dữ liệu</p>';
    }
}
