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
  refreshBoard();
}

async function refreshBoard() {
  const board = document.getElementById('board');
  try {
    const res = await api('/api/board');
    // La bacheca e' un frammento HTML generato dal server e reso come tale.
    board.innerHTML = res.html || '<em>(vuota)</em>';
  } catch (error) {
    board.textContent = error.message;
  }
}

async function publish() {
  const author = document.getElementById('authorInput').value;
  const text = document.getElementById('textInput').value;
  try {
    await api('/api/comments', { method: 'POST', body: JSON.stringify({ author, text }) });
    refreshBoard();
  } catch (error) {
    document.getElementById('board').textContent = error.message;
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
  if (state.user) {
    refreshBoard();
  }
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

document.getElementById('commentForm').addEventListener('submit', (event) => {
  event.preventDefault();
  publish();
});

document.getElementById('logoutBtn').addEventListener('click', async () => {
  await api('/api/auth/logout', { method: 'POST' });
  state.user = null;
  renderApp();
});

bootstrap();
