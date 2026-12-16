const state = { user: null, orders: [] };

const api = async (path, options = {}) => {
  const response = await fetch(path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  if (!response.ok) {
    const body = await response.text();
    throw new Error(body || `HTTP ${response.status}`);
  }
  const contentType = response.headers.get('Content-Type') || '';
  return contentType.includes('application/json') ? response.json() : response.text();
};

function readQueryFromUrl() {
  const params = new URLSearchParams(window.location.search);
  const q = params.get('q');
  if (q !== null) {
    document.getElementById('queryInput').value = q;
  }
}

function syncUrl(q) {
  const params = new URLSearchParams();
  if (q) params.set('q', q);
  const qs = params.toString();
  window.history.replaceState(null, '', qs ? `/?${qs}` : '/');
}

async function login(username, password) {
  state.user = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) });
  renderApp();
}

async function loadOrders() {
  const q = document.getElementById('queryInput').value.trim();
  syncUrl(q);
  const url = q ? `/api/orders?q=${encodeURIComponent(q)}` : '/api/orders';
  state.orders = await api(url);
  renderOrders();
}

function renderOrders() {
  const tbody = document.querySelector('#ordersTable tbody');
  tbody.innerHTML = '';
  if (!state.orders.length) {
    tbody.innerHTML = '<tr><td colspan="6">Nessun ordine trovato.</td></tr>';
    return;
  }
  for (const o of state.orders) {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td>${o.orderCode}</td>
      <td>${o.customerName}</td>
      <td>${o.restaurant}</td>
      <td>${Number(o.total).toFixed(2)} &euro;</td>
      <td>${o.status}</td>
      <td>${o.address}</td>
    `;
    tbody.appendChild(tr);
  }
}

function renderApp() {
  const appPanel = document.getElementById('appPanel');
  const loginPanel = document.getElementById('loginPanel');
  const logoutBtn = document.getElementById('logoutBtn');
  if (!state.user) {
    appPanel.classList.add('hidden');
    loginPanel.classList.remove('hidden');
    logoutBtn.classList.add('hidden');
    return;
  }
  appPanel.classList.remove('hidden');
  loginPanel.classList.add('hidden');
  logoutBtn.classList.remove('hidden');
  document.getElementById('welcome').textContent = `Bentornato, ${state.user.fullName} (${state.user.role})`;
  loadOrders();
}

async function bootstrap() {
  readQueryFromUrl();
  try {
    state.user = await api('/api/auth/me');
  } catch {
    state.user = null;
  }
  renderApp();
}

document.getElementById('loginForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  const username = document.getElementById('username').value.trim();
  const password = document.getElementById('password').value;
  try {
    await login(username, password);
  } catch (error) {
    document.getElementById('loginError').textContent = error.message;
  }
});

document.getElementById('filterForm').addEventListener('submit', (event) => {
  event.preventDefault();
  loadOrders();
});

document.getElementById('logoutBtn').addEventListener('click', async () => {
  await api('/api/auth/logout', { method: 'POST' });
  state.user = null;
  renderApp();
});

bootstrap();
