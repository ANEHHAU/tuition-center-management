/**
 * course.js - Quản lý khóa học (CRUD)
 */
const CourseManager = {
    apiBase: '',
    role: 'TEACHER',

    init(role) {
        this.role = role;
        this.apiBase = role === 'ADMIN' ? '/api/admin/courses' : '/api/teacher/courses';
        if (document.getElementById('courses-tbody')) {
            this.loadCourses();
        }
    },

    async loadCourses() {
        try {
            const courses = await apiFetch(this.apiBase);
            this.renderTable(courses);
        } catch (e) {
            const err = document.getElementById('error-msg');
            if (err) err.textContent = e.message || 'Lỗi tải khóa học';
        }
    },

    renderTable(courses) {
        const tbody = document.getElementById('courses-tbody');
        if (!tbody) return;
        const esc = window.escapeHtml || (s => String(s ?? ''));
        tbody.innerHTML = courses.map(c => `
            <tr class="border-b hover:bg-gray-50">
                <td class="px-4 py-3 text-sm">${Number(c.id)}</td>
                <td class="px-4 py-3 text-sm font-medium">${esc(c.name)}</td>
                <td class="px-4 py-3 text-sm">${Number(c.pricePerSession).toLocaleString('vi-VN')}đ</td>
                <td class="px-4 py-3 text-sm">${esc(c.status || 'ACTIVE')}</td>
                <td class="px-4 py-3 text-sm">${Number(c.groupCount || 0)}</td>
                <td class="px-4 py-3 text-sm space-x-2">
                    <a href="course-form?id=${Number(c.id)}" class="text-blue-600 hover:underline">Sửa</a>
                    <button onclick="CourseManager.deleteCourse(${Number(c.id)})" class="text-red-600 hover:underline">Xóa</button>
                </td>
            </tr>
        `).join('');
    },

    async submitForm(e) {
        e.preventDefault();
        const err = document.getElementById('error-msg');
        if (err) err.textContent = '';
        const form = e.target;
        const id = form.dataset.id;
        const price = parseFloat(form.pricePerSession.value);
        if (!form.name.value.trim()) {
            if (err) err.textContent = 'Tên khóa học không được để trống';
            return;
        }
        if (isNaN(price) || price <= 0) {
            if (err) err.textContent = 'Giá mỗi buổi phải lớn hơn 0';
            return;
        }
        const body = {
            name: form.name.value.trim(),
            pricePerSession: price,
            description: form.description.value,
            status: form.status.value
        };
        if (form.teacherId) {
            const tid = parseInt(form.teacherId.value, 10);
            if (!tid) {
                if (err) err.textContent = 'Vui lòng chọn giáo viên phụ trách';
                return;
            }
            body.teacherId = tid;
        }
        try {
            if (id) {
                await apiFetch(this.apiBase + '/' + id, { method: 'PUT', body: JSON.stringify(body) });
            } else {
                await apiFetch(this.apiBase, { method: 'POST', body: JSON.stringify(body) });
            }
            alert('Lưu thành công!');
            window.location.href = this.role === 'ADMIN' ? '/admin/courses' : '/teacher/courses';
        } catch (e) {
            if (err) err.textContent = e.message;
        }
    },

    async deleteCourse(id) {
        if (!confirm('Bạn chắc chắn muốn xóa khóa học này?')) return;
        try {
            await apiFetch(this.apiBase + '/' + id, { method: 'DELETE' });
            this.loadCourses();
        } catch (e) {
            alert(e.message);
        }
    },

    async loadFormData(id) {
        if (!id) return;
        try {
            const c = await apiFetch(this.apiBase + '/' + id);
            const form = document.getElementById('course-form');
            form.dataset.id = c.id;
            form.name.value = c.name;
            form.pricePerSession.value = c.pricePerSession;
            form.description.value = c.description || '';
            form.status.value = c.status || 'ACTIVE';
            if (form.teacherId && c.teacherId) {
                form.teacherId.value = c.teacherId;
                const disp = document.getElementById('selected-teacher-display');
                if (disp) disp.value = `[ID: ${c.teacherId}] ${c.teacherName || ''}`;
            }
        } catch (e) {
            const err = document.getElementById('error-msg');
            if (err) err.textContent = e.message;
        }
    }
};
window.CourseManager = CourseManager;
