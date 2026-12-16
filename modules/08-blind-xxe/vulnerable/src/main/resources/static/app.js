const state = { user: null };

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

async function login(username, password) {
  state.user = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) });
  renderApp();
}

async function parseInvoice() {
  const xml = document.getElementById('xmlInput').value;
  const out = document.getElementById('output');
  out.textContent = 'Analisi...';
  try {
    const response = await fetch('/api/invoices/parse', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/xml' },
      body: xml,
    });
    const text = await response.text();
    out.textContent = text;
  } catch (error) {
    out.textContent = error.message;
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
}

async function bootstrap() {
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

document.getElementById('invoiceForm').addEventListener('submit', (event) => {
  event.preventDefault();
  parseInvoice();
});

document.getElementById('logoutBtn').addEventListener('click', async () => {
  await api('/api/auth/logout', { method: 'POST' });
  state.user = null;
  renderApp();
});

bootstrap();
