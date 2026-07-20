(() => {
    const shell = document.querySelector('#dashboard-shell');
    if (!shell) return;

    const state = {
        view: 'links',
        links: [],
        blacklist: [],
        loading: { links: false, blacklist: false }
    };

    const elements = {
        title: document.querySelector('#view-title'),
        refresh: document.querySelector('#refresh-view'),
        linkBody: document.querySelector('#link-table-body'),
        linkCount: document.querySelector('#link-count'),
        linkSearch: document.querySelector('#link-search'),
        blacklistBody: document.querySelector('#blacklist-table-body'),
        blacklistCount: document.querySelector('#blacklist-count'),
        blacklistForm: document.querySelector('#blacklist-form'),
        blacklistIp: document.querySelector('#blacklist-ip'),
        accountForm: document.querySelector('#account-form'),
        toastRegion: document.querySelector('#toast-region'),
        sidebarOpen: document.querySelector('#sidebar-open'),
        sidebarScrim: document.querySelector('#sidebar-scrim'),
        sidebarCollapse: document.querySelector('#sidebar-collapse')
    };

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
    const viewTitles = { links: '短链管理', blacklist: 'IP 黑名单', account: '账户设置' };

    class ApiError extends Error {
        constructor(status, message, payload) {
            super(message || `HTTP ${status}`);
            this.status = status;
            this.payload = payload;
        }
    }

    const request = async (url, options = {}) => {
        const headers = { Accept: 'application/json', ...(options.headers || {}) };
        if (options.body) headers['Content-Type'] = 'application/json';
        if (csrfToken && csrfHeader && options.method && options.method !== 'GET') {
            headers[csrfHeader] = csrfToken;
        }

        const response = await fetch(url, { ...options, headers });
        const contentType = response.headers.get('content-type') || '';
        let payload;
        if (contentType.includes('application/json')) {
            payload = await response.json().catch(() => null);
        } else {
            const text = await response.text();
            payload = text ? { message: text } : null;
        }
        if (!response.ok) throw new ApiError(response.status, payload?.message || response.statusText, payload);
        return payload?.data;
    };

    const errorMessage = (error) => {
        if (error?.status === 401 || error?.status === 403) return '登录状态已失效，请重新登录。';
        if (error?.status === 404) return '请求的记录不存在或已被删除。';
        if (error?.status === 409) return '该记录已存在或状态没有变化。';
        if (error?.status >= 500) return '服务暂时不可用，请稍后重试。';
        return error?.message || '操作失败，请重试。';
    };

    const showToast = (message, type = 'success') => {
        const toast = document.createElement('div');
        toast.className = `toast${type === 'error' ? ' is-error' : ''}`;
        toast.setAttribute('role', type === 'error' ? 'alert' : 'status');
        toast.textContent = message;
        elements.toastRegion.append(toast);
        const remove = () => {
            toast.classList.add('is-leaving');
            setTimeout(() => toast.remove(), 180);
        };
        setTimeout(remove, 3600);
    };

    const formatDate = (value) => {
        if (!value) return '—';
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ');
        return new Intl.DateTimeFormat('zh-CN', {
            year: 'numeric', month: '2-digit', day: '2-digit',
            hour: '2-digit', minute: '2-digit', hour12: false
        }).format(date).replaceAll('/', '-');
    };

    const makeCell = (text, className = '') => {
        const cell = document.createElement('td');
        cell.textContent = text;
        if (className) cell.className = className;
        return cell;
    };

    const setTableState = (body, colSpan, message) => {
        body.replaceChildren();
        const row = document.createElement('tr');
        const cell = makeCell(message, 'table-state');
        cell.colSpan = colSpan;
        row.append(cell);
        body.append(row);
    };

    const safeHttpUrl = (value) => {
        try {
            const url = new URL(value);
            return url.protocol === 'http:' || url.protocol === 'https:' ? url.href : null;
        } catch (_) {
            return null;
        }
    };

    const renderLinks = () => {
        if (state.loading.links) {
            setTableState(elements.linkBody, 6, '正在加载短链…');
            return;
        }

        const query = elements.linkSearch.value.trim().toLocaleLowerCase();
        const filtered = state.links.filter((link) => {
            if (!query) return true;
            return [link.shortLink, link.target, link.creatorIp]
                .some((value) => String(value || '').toLocaleLowerCase().includes(query));
        });
        elements.linkCount.textContent = String(filtered.length);
        elements.linkBody.replaceChildren();

        if (!filtered.length) {
            setTableState(elements.linkBody, 6, query ? '没有符合查询条件的短链。' : '还没有短链记录。');
            return;
        }

        filtered.forEach((link) => {
            const row = document.createElement('tr');

            const codeCell = document.createElement('td');
            const codeLink = document.createElement('a');
            codeLink.className = 'short-code';
            codeLink.href = `/${encodeURIComponent(link.shortLink)}`;
            codeLink.target = '_blank';
            codeLink.rel = 'noopener noreferrer';
            codeLink.textContent = link.shortLink || '—';
            codeCell.append(codeLink);

            const targetCell = document.createElement('td');
            targetCell.className = 'target-cell';
            const targetUrl = safeHttpUrl(link.target);
            if (targetUrl) {
                const targetLink = document.createElement('a');
                targetLink.className = 'target-link';
                targetLink.href = targetUrl;
                targetLink.target = '_blank';
                targetLink.rel = 'noopener noreferrer';
                targetLink.title = link.target;
                targetLink.textContent = link.target;
                targetCell.append(targetLink);
            } else {
                targetCell.textContent = link.target || '—';
            }

            const statusCell = document.createElement('td');
            const status = document.createElement('span');
            status.className = `status-badge${link.enabled ? '' : ' is-disabled'}`;
            status.textContent = link.enabled ? '可用' : '已停用';
            statusCell.append(status);

            const actionCell = document.createElement('td');
            actionCell.className = 'cell-actions';
            const action = document.createElement('button');
            action.type = 'button';
            action.className = `text-button${link.enabled ? ' is-danger' : ''}`;
            action.dataset.linkAction = link.enabled ? 'ban' : 'unban';
            action.dataset.linkId = String(link.id);
            action.textContent = link.enabled ? '停用' : '启用';
            actionCell.append(action);

            row.append(
                codeCell,
                targetCell,
                makeCell(link.creatorIp || '—', 'mono-cell'),
                makeCell(formatDate(link.createdAt), 'date-cell'),
                statusCell,
                actionCell
            );
            elements.linkBody.append(row);
        });
    };

    const renderBlacklist = () => {
        elements.blacklistCount.textContent = String(state.blacklist.length);
        if (state.loading.blacklist) {
            setTableState(elements.blacklistBody, 3, '正在加载黑名单…');
            return;
        }

        elements.blacklistBody.replaceChildren();
        if (!state.blacklist.length) {
            setTableState(elements.blacklistBody, 3, '黑名单为空。');
            return;
        }

        state.blacklist.forEach((item) => {
            const row = document.createElement('tr');
            const actionCell = document.createElement('td');
            actionCell.className = 'cell-actions';
            const action = document.createElement('button');
            action.type = 'button';
            action.className = 'text-button is-danger';
            action.dataset.ipAction = 'unban';
            action.dataset.ip = item.ip;
            action.textContent = '移除';
            actionCell.append(action);
            row.append(
                makeCell(item.ip || '—', 'mono-cell'),
                makeCell(formatDate(item.banTime), 'date-cell'),
                actionCell
            );
            elements.blacklistBody.append(row);
        });
    };

    const loadLinks = async (notify = false) => {
        state.loading.links = true;
        renderLinks();
        try {
            const data = await request('/back/links');
            state.links = Array.isArray(data) ? data : [];
            if (notify) showToast('短链列表已刷新。');
        } catch (error) {
            state.links = [];
            setTableState(elements.linkBody, 6, errorMessage(error));
            showToast(errorMessage(error), 'error');
            return;
        } finally {
            state.loading.links = false;
        }
        renderLinks();
    };

    const loadBlacklist = async (notify = false) => {
        state.loading.blacklist = true;
        renderBlacklist();
        try {
            const data = await request('/back/ip/black');
            state.blacklist = Array.isArray(data) ? data : [];
            if (notify) showToast('黑名单已刷新。');
        } catch (error) {
            state.blacklist = [];
            setTableState(elements.blacklistBody, 3, errorMessage(error));
            showToast(errorMessage(error), 'error');
            return;
        } finally {
            state.loading.blacklist = false;
        }
        renderBlacklist();
    };

    const setView = (name) => {
        if (!viewTitles[name]) return;
        state.view = name;
        elements.title.textContent = viewTitles[name];
        document.querySelectorAll('[data-view]').forEach((view) => {
            const active = view.dataset.view === name;
            view.hidden = !active;
            view.classList.toggle('is-active', active);
        });
        document.querySelectorAll('[data-view-target]').forEach((button) => {
            const active = button.dataset.viewTarget === name;
            button.classList.toggle('is-active', active);
            button.setAttribute('aria-current', active ? 'page' : 'false');
        });
        shell.classList.remove('is-mobile-open');
        elements.sidebarOpen.setAttribute('aria-expanded', 'false');
        if (name === 'blacklist' && !state.blacklist.length) loadBlacklist();
    };

    document.querySelectorAll('[data-view-target]').forEach((button) => {
        button.addEventListener('click', () => setView(button.dataset.viewTarget));
    });

    elements.linkSearch.addEventListener('input', renderLinks);

    elements.linkBody.addEventListener('click', async (event) => {
        const button = event.target.closest('[data-link-action]');
        if (!button) return;
        const link = state.links.find((item) => String(item.id) === button.dataset.linkId);
        if (!link) return;
        const isBan = button.dataset.linkAction === 'ban';
        if (!window.confirm(`确定${isBan ? '停用' : '启用'}短链 ${link.shortLink} 吗？`)) return;
        button.disabled = true;
        try {
            await request(`/back/link/${isBan ? 'ban' : 'unban'}`, {
                method: 'POST', body: JSON.stringify({ value: link.id })
            });
            link.enabled = !isBan;
            renderLinks();
            showToast(`短链已${isBan ? '停用' : '启用'}。`);
        } catch (error) {
            showToast(errorMessage(error), 'error');
            button.disabled = false;
        }
    });

    elements.blacklistBody.addEventListener('click', async (event) => {
        const button = event.target.closest('[data-ip-action="unban"]');
        if (!button) return;
        const ip = button.dataset.ip;
        if (!window.confirm(`确定从黑名单移除 ${ip} 吗？`)) return;
        button.disabled = true;
        try {
            await request('/back/ip/unban', { method: 'POST', body: JSON.stringify({ value: ip }) });
            state.blacklist = state.blacklist.filter((item) => item.ip !== ip);
            renderBlacklist();
            showToast('IP 已从黑名单移除。');
        } catch (error) {
            showToast(errorMessage(error), 'error');
            button.disabled = false;
        }
    });

    const isIpAddress = (value) => {
        const ipv4 = value.match(/^(\d{1,3})(?:\.(\d{1,3})){3}$/);
        if (ipv4) return value.split('.').every((part) => Number(part) <= 255);
        return value.includes(':') && /^[0-9a-f:]+$/i.test(value) && value.length <= 45;
    };

    elements.blacklistForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const ip = elements.blacklistIp.value.trim();
        if (!isIpAddress(ip)) {
            showToast('请输入有效的 IPv4 或 IPv6 地址。', 'error');
            elements.blacklistIp.focus();
            return;
        }
        const button = elements.blacklistForm.querySelector('button[type="submit"]');
        button.disabled = true;
        try {
            await request('/back/ip/ban', { method: 'POST', body: JSON.stringify({ value: ip }) });
            elements.blacklistIp.value = '';
            showToast('IP 已加入黑名单。');
            await loadBlacklist();
        } catch (error) {
            showToast(errorMessage(error), 'error');
        } finally {
            button.disabled = false;
        }
    });

    document.querySelector('#show-account-passwords').addEventListener('change', (event) => {
        const type = event.target.checked ? 'text' : 'password';
        document.querySelector('#current-password').type = type;
        document.querySelector('#new-password').type = type;
    });

    elements.accountForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const payload = {
            name: document.querySelector('#current-name').value.trim(),
            password: document.querySelector('#current-password').value,
            newName: document.querySelector('#new-name').value.trim(),
            newPassword: document.querySelector('#new-password').value
        };
        if (!payload.newName && !payload.newPassword) {
            showToast('请填写新的用户名或密码。', 'error');
            return;
        }
        if (payload.newPassword && payload.newPassword.length < 6) {
            showToast('新密码至少需要 6 个字符。', 'error');
            return;
        }

        const button = elements.accountForm.querySelector('button[type="submit"]');
        button.disabled = true;
        try {
            await request('/back/updateProfile', { method: 'POST', body: JSON.stringify(payload) });
            window.location.assign('/backLogin?logout');
        } catch (error) {
            // The current backend invalidates the session and reports a successful update as HTTP 401.
            if (error.status === 401 && error.message === 'Admin profile updated successfully') {
                showToast('账户已更新，请重新登录。');
                setTimeout(() => window.location.assign('/backLogin?logout'), 650);
                return;
            }
            showToast(errorMessage(error), 'error');
            button.disabled = false;
        }
    });

    elements.refresh.addEventListener('click', async () => {
        elements.refresh.disabled = true;
        try {
            if (state.view === 'links') await loadLinks(true);
            if (state.view === 'blacklist') await loadBlacklist(true);
            if (state.view === 'account') showToast('账户表单已是最新状态。');
        } finally {
            elements.refresh.disabled = false;
        }
    });

    elements.sidebarOpen.addEventListener('click', () => {
        const open = shell.classList.toggle('is-mobile-open');
        elements.sidebarOpen.setAttribute('aria-expanded', String(open));
    });
    elements.sidebarScrim.addEventListener('click', () => {
        shell.classList.remove('is-mobile-open');
        elements.sidebarOpen.setAttribute('aria-expanded', 'false');
    });
    elements.sidebarCollapse.addEventListener('click', () => {
        const collapsed = shell.classList.toggle('is-collapsed');
        elements.sidebarCollapse.setAttribute('aria-label', collapsed ? '展开导航' : '收起导航');
        elements.sidebarCollapse.setAttribute('title', collapsed ? '展开导航' : '收起导航');
        try { localStorage.setItem('kilink-sidebar-collapsed', String(collapsed)); } catch (_) { }
    });
    try {
        if (localStorage.getItem('kilink-sidebar-collapsed') === 'true') shell.classList.add('is-collapsed');
    } catch (_) { }

    setView('links');
    loadLinks();
})();
