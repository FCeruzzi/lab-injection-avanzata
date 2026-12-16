(() => {
    const STATUS_LABELS = {
        CREATED: 'Creata',
        IN_TRANSIT: 'In transito',
        OUT_FOR_DELIVERY: 'In consegna',
        DELIVERED: 'Consegnata',
        EXCEPTION: 'Eccezione'
    };

    const $ = (id) => document.getElementById(id);
    const state = { user: null, page: 0, size: 10, hasMore: false };
    const SORT_VALUES = new Set(['created_at', 'eta', 'tracking_code', 'weight_kg', 'status']);
    const DIR_VALUES = new Set(['asc', 'desc']);

    async function api(path, options = {}) {
        const response = await fetch(path, {
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json' },
            ...options
        });
        if (response.status === 204) return null;
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            const error = new Error(body.error || 'Errore imprevisto');
            error.status = response.status;
            throw error;
        }
        return body;
    }

    function cell(text) {
        const td = document.createElement('td');
        td.textContent = text == null ? '' : String(text);
        return td;
    }

    function formatDate(value) {
        return value ? new Date(value).toLocaleString('it-IT') : '';
    }

    function getQueryState() {
        const params = new URLSearchParams(window.location.search);
        return {
            q: params.get('q') || '',
            city: params.get('city') || '',
            status: params.get('status') || '',
            sort: params.get('sort') || 'created_at',
            dir: params.get('dir') || 'desc',
            page: Math.max(parseInt(params.get('page') || '0', 10) || 0, 0),
            size: Math.min(Math.max(parseInt(params.get('size') || String(state.size), 10) || state.size, 1), 100)
        };
    }

    function writeQueryState(query) {
        const params = new URLSearchParams();
        Object.entries(query).forEach(([k, v]) => {
            if (v !== '' && v !== null && v !== undefined) {
                params.set(k, String(v));
            }
        });
        const suffix = params.toString();
        history.pushState({}, '', suffix ? `?${suffix}` : window.location.pathname);
    }

    function applyQueryToForm(query) {
        const form = $('search-form');
        form.q.value = query.q;
        form.city.value = query.city;
        form.status.value = query.status;
        form.sort.value = SORT_VALUES.has(query.sort) ? query.sort : 'created_at';
        form.dir.value = DIR_VALUES.has(query.dir.toLowerCase()) ? query.dir.toLowerCase() : 'desc';
    }

    function showApp(user) {
        state.user = user;
        $('login-view').classList.add('hidden');
        $('app-view').classList.remove('hidden');
        $('session-box').classList.remove('hidden');
        $('session-user').textContent = `${user.fullName} (${user.role})`;
        $('audit-tab').classList.toggle('hidden', user.role !== 'ADMIN');
        loadStats();
        const query = getQueryState();
        state.size = query.size;
        applyQueryToForm(query);
        search(query);
    }

    function showLogin() {
        state.user = null;
        $('app-view').classList.add('hidden');
        $('session-box').classList.add('hidden');
        $('login-view').classList.remove('hidden');
    }

    async function loadStats() {
        const stats = await api('/api/stats');
        const box = $('stats');
        box.replaceChildren();
        Object.entries(stats).forEach(([status, total]) => {
            const div = document.createElement('div');
            div.className = 'stat';
            const strong = document.createElement('strong');
            strong.textContent = total;
            div.append(strong, document.createTextNode(STATUS_LABELS[status] || status));
            box.append(div);
        });
    }

    async function search(query, updateUrl = true) {
        $('search-error').textContent = '';
        const params = new URLSearchParams();
        ['q', 'city', 'status', 'sort', 'dir'].forEach((key) => {
            if (query[key] !== '') {
                params.set(key, query[key]);
            }
        });
        params.set('page', String(query.page));
        params.set('size', String(query.size));
        if (updateUrl) {
            writeQueryState(query);
        }
        try {
            const result = await api('/api/shipments?' + params.toString());
            state.page = result.page;
            state.size = query.size;
            state.hasMore = result.hasMore;
            renderResults(result.items);
        } catch (e) {
            $('search-error').textContent = e.message;
        }
    }

    function renderResults(items) {
        const tbody = $('results').querySelector('tbody');
        tbody.replaceChildren();
        items.forEach((s) => {
            const tr = document.createElement('tr');
            tr.className = 'clickable';
            tr.append(cell(s.trackingCode), cell(s.customerName),
                cell(`${s.originCity} -> ${s.destinationCity}`),
                cell(STATUS_LABELS[s.status] || s.status), cell(s.serviceLevel),
                cell(s.weightKg), cell(s.eta));
            tr.addEventListener('click', () => showDetail(s.id));
            tbody.append(tr);
        });
        if (items.length === 0) {
            const tr = document.createElement('tr');
            const td = cell('Nessuna spedizione trovata');
            td.colSpan = 7;
            tr.append(td);
            tbody.append(tr);
        }
        $('page-label').textContent = `Pagina ${state.page + 1}`;
        $('prev-btn').disabled = state.page === 0;
        $('next-btn').disabled = !state.hasMore;
    }

    async function showDetail(id) {
        try {
            const [shipment, events] = await Promise.all([
                api(`/api/shipments/${id}`),
                api(`/api/shipments/${id}/events`)
            ]);
            $('detail-code').textContent = shipment.trackingCode;
            const fields = $('detail-fields');
            fields.replaceChildren();
            const rows = [
                ['Cliente', shipment.customerName],
                ['Origine', shipment.originCity],
                ['Destinazione', shipment.destinationCity],
                ['Stato', STATUS_LABELS[shipment.status] || shipment.status],
                ['Servizio', shipment.serviceLevel],
                ['Peso (kg)', shipment.weightKg],
                ['Creata il', formatDate(shipment.createdAt)],
                ['Consegna prevista', shipment.eta]
            ];
            if (shipment.internalNotes !== undefined) rows.push(['Note interne', shipment.internalNotes]);
            rows.forEach(([label, value]) => {
                const dt = document.createElement('dt');
                dt.textContent = label;
                const dd = document.createElement('dd');
                dd.textContent = value == null ? '' : String(value);
                fields.append(dt, dd);
            });
            const list = $('detail-events');
            list.replaceChildren();
            events.forEach((ev) => {
                const li = document.createElement('li');
                li.textContent = `${formatDate(ev.eventTime)} - ${ev.location}: ${ev.description}`;
                list.append(li);
            });
            $('detail').classList.remove('hidden');
            $('detail').scrollIntoView({ behavior: 'smooth' });
        } catch (e) {
            $('search-error').textContent = e.message;
        }
    }

    async function loadAudit() {
        const tbody = $('audit-table').querySelector('tbody');
        tbody.replaceChildren();
        try {
            const entries = await api('/api/admin/audit');
            entries.forEach((e) => {
                const tr = document.createElement('tr');
                tr.append(cell(formatDate(e.createdAt)), cell(e.username), cell(e.action), cell(e.detail));
                tbody.append(tr);
            });
        } catch (e) {
            const tr = document.createElement('tr');
            const td = cell(e.message);
            td.colSpan = 4;
            tr.append(td);
            tbody.append(tr);
        }
    }

    function switchTab(name) {
        document.querySelectorAll('.tabs button').forEach((b) =>
            b.classList.toggle('active', b.dataset.tab === name));
        $('tab-shipments').classList.toggle('hidden', name !== 'shipments');
        $('tab-audit').classList.toggle('hidden', name !== 'audit');
        if (name === 'audit') loadAudit();
    }

    $('login-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        $('login-error').textContent = '';
        const data = Object.fromEntries(new FormData(event.target));
        try {
            showApp(await api('/api/auth/login', { method: 'POST', body: JSON.stringify(data) }));
        } catch (e) {
            $('login-error').textContent = e.message;
        }
    });

    $('logout-btn').addEventListener('click', async () => {
        await api('/api/auth/logout', { method: 'POST' });
        showLogin();
    });

    $('search-form').addEventListener('submit', (event) => {
        event.preventDefault();
        $('detail').classList.add('hidden');
        const form = new FormData(event.target);
        const query = {
            q: (form.get('q') || '').toString(),
            city: (form.get('city') || '').toString(),
            status: (form.get('status') || '').toString(),
            sort: (form.get('sort') || 'created_at').toString(),
            dir: (form.get('dir') || 'desc').toString(),
            page: 0,
            size: state.size
        };
        search(query);
    });
    $('prev-btn').addEventListener('click', () => {
        const query = getQueryState();
        query.page = Math.max(state.page - 1, 0);
        query.size = state.size;
        search(query);
    });
    $('next-btn').addEventListener('click', () => {
        const query = getQueryState();
        query.page = state.page + 1;
        query.size = state.size;
        search(query);
    });
    document.querySelectorAll('.tabs button').forEach((b) =>
        b.addEventListener('click', () => switchTab(b.dataset.tab)));

    window.addEventListener('popstate', () => {
        if (!state.user) {
            return;
        }
        const query = getQueryState();
        applyQueryToForm(query);
        search(query, false);
    });

    api('/api/auth/me').then(showApp).catch(showLogin);
})();
