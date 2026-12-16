const state = { user: null, students: [] };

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
  const q = new URLSearchParams(window.location.search).get('q');
  if (q !== null) document.getElementById('queryInput').value = q;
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

async function loadStudents() {
  const q = document.getElementById('queryInput').value.trim();
  syncUrl(q);
  const url = q ? `/api/classmates?q=${encodeURIComponent(q)}` : '/api/classmates';
  state.students = await api(url);
  renderStudents();
}

function renderStudents() {
  const tbody = document.querySelector('#studentsTable tbody');
  tbody.innerHTML = '';
  if (!state.students.length) {
    tbody.innerHTML = '<tr><td colspan="4">Nessuno studente trovato.</td></tr>';
    return;
  }
  for (const s of state.students) {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td>${s.fullName}</td>
      <td>${s.email || '-'}</td>
      <td>${s.matricola || '-'}</td>
      <td>${s.course || '-'}</td>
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
  loadStudents();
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
  loadStudents();
});

document.getElementById('logoutBtn').addEventListener('click', async () => {
  await api('/api/auth/logout', { method: 'POST' });
  state.user = null;
  renderApp();
});

bootstrap();
