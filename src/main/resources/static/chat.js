const form = document.getElementById('chat-form');
const chatDiv = document.getElementById('chat');
const messageEl = document.getElementById('message');
const sendBtn = document.getElementById('send-btn');
const themeToggle = document.getElementById('theme-toggle');
const clearChatBtn = document.getElementById('clear-chat-btn');
const attachmentInput = document.getElementById('attachment');
const attachmentPreview = document.getElementById('attachment-preview');
const attachmentName = document.getElementById('attachment-name');
const removeAttachmentBtn = document.getElementById('remove-attachment');
const modeTabs = document.querySelectorAll('[data-app-mode]');
const chatView = document.getElementById('chat-view');
const imageView = document.getElementById('image-view');
const modeEyebrow = document.getElementById('mode-eyebrow');
const modeTitle = document.getElementById('mode-title');
const endpointTag = document.getElementById('endpoint-tag');
const imageForm = document.getElementById('image-form');
const imagePrompt = document.getElementById('image-prompt');
const imageModeInputs = document.querySelectorAll('input[name="image-mode"]');
const transformUpload = document.getElementById('transform-upload');
const imageAttachment = document.getElementById('image-attachment');
const imageAttachmentName = document.getElementById('image-attachment-name');
const imageSubmit = document.getElementById('image-submit');
const imageError = document.getElementById('image-error');
const imageResult = document.getElementById('image-result');
const generatedImage = document.getElementById('generated-image');
const downloadImage = document.getElementById('download-image');
const themeLabel = themeToggle.querySelector('.theme-label');
const themeIcon = themeToggle.querySelector('.theme-icon');
const authView = document.getElementById('auth-view');
const authForm = document.getElementById('auth-form');
const authTitle = document.getElementById('auth-title');
const authUsername = document.getElementById('auth-username');
const authPassword = document.getElementById('auth-password');
const authError = document.getElementById('auth-error');
const authSubmit = document.getElementById('auth-submit');
const authToggle = document.getElementById('auth-toggle');
const appView = document.getElementById('app-view');
const currentUser = document.getElementById('current-user');
const logoutBtn = document.getElementById('logout-btn');
let chatGeneration = 0;
let registrationMode = false;

const themeOrder = ['system', 'light', 'dark'];

function getSystemTheme() {
  return window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark';
}

function applyTheme(theme) {
  const effectiveTheme = theme === 'system' ? getSystemTheme() : theme;
  document.body.classList.toggle('light-theme', effectiveTheme === 'light');

  const currentIndex = themeOrder.indexOf(theme);
  const nextTheme = themeOrder[(currentIndex + 1) % themeOrder.length];
  themeLabel.textContent = theme === 'system' ? 'Auto' : theme.charAt(0).toUpperCase() + theme.slice(1);
  themeIcon.textContent = theme === 'dark' ? '🌙' : theme === 'light' ? '☀️' : '◐';
  themeToggle.setAttribute('data-theme', theme);
  themeToggle.setAttribute('aria-label', `Current theme: ${theme}. Click to cycle themes.`);
  localStorage.setItem('ollama-theme', theme);
  return nextTheme;
}

function showAuthView(message = '') {
  localStorage.removeItem('ollama-jwt');
  localStorage.removeItem('ollama-username');
  clearUserView();
  authView.hidden = false;
  appView.hidden = true;
  currentUser.hidden = true;
  logoutBtn.hidden = true;
  setAuthMode(false);
  authError.textContent = message;
  authError.hidden = !message;
}

function showAuthenticatedView(username) {
  clearUserView();
  authView.hidden = true;
  appView.hidden = false;
  currentUser.textContent = username;
  currentUser.hidden = false;
  logoutBtn.hidden = false;
  authError.hidden = true;
  setAppMode('chat');
  addWelcomeMessage();
}

function clearUserView() {
  chatGeneration++;
  chatDiv.replaceChildren();
  hideTypingIndicator();
  imageResult.hidden = true;
  generatedImage.removeAttribute('src');
  downloadImage.removeAttribute('href');
  imagePrompt.value = '';
  imageAttachment.value = '';
  imageAttachmentName.textContent = '';
  clearAttachment();
}

function setAuthMode(registering) {
  registrationMode = registering;
  authTitle.textContent = registering ? 'Create account' : 'Sign in';
  authSubmit.textContent = registering ? 'Create account' : 'Sign in';
  authToggle.textContent = registering ? 'Already have an account? Sign in' : 'Create an account';
  authPassword.autocomplete = registering ? 'new-password' : 'current-password';
  authPassword.value = '';
  authError.hidden = true;
  authError.textContent = '';
}

async function fetchWithAuth(url, options = {}) {
  const headers = new Headers(options.headers || {});
  const token = localStorage.getItem('ollama-jwt');
  if (token) headers.set('Authorization', `Bearer ${token}`);
  const response = await fetch(url, { ...options, headers });
  if (response.status === 401) {
    showAuthView('Your session expired. Sign in again.');
  }
  return response;
}

async function restoreSession() {
  const token = localStorage.getItem('ollama-jwt');
  if (!token) {
    showAuthView();
    return;
  }
  try {
    const response = await fetch('/api/auth/me', {
      headers: { Authorization: `Bearer ${token}` }
    });
    if (!response.ok) {
      showAuthView('Your session expired. Sign in again.');
      return;
    }
    const identity = await response.json();
    localStorage.setItem('ollama-username', identity.username);
    showAuthenticatedView(identity.username);
  } catch {
    showAuthView('Unable to verify your session. Sign in again.');
  }
}

const savedTheme = localStorage.getItem('ollama-theme') || 'system';
applyTheme(savedTheme);

themeToggle.addEventListener('click', () => {
  const current = themeToggle.getAttribute('data-theme') || savedTheme;
  const currentIndex = themeOrder.indexOf(current);
  const next = themeOrder[(currentIndex + 1) % themeOrder.length];
  applyTheme(next);
});

window.matchMedia('(prefers-color-scheme: light)').addEventListener('change', () => {
  if ((localStorage.getItem('ollama-theme') || 'system') === 'system') {
    applyTheme('system');
  }
});

function appendMessage(sender, text) {
  const el = document.createElement('div');
  el.className = 'message ' + sender;
  el.textContent = text;
  chatDiv.appendChild(el);
  chatDiv.scrollTop = chatDiv.scrollHeight;
}

function showTypingIndicator() {
  const typing = document.createElement('div');
  typing.className = 'typing-indicator';
  typing.innerHTML = '<span></span><span></span><span></span>';
  typing.id = 'typing-indicator';
  chatDiv.appendChild(typing);
  chatDiv.scrollTop = chatDiv.scrollHeight;
}

function hideTypingIndicator() {
  const typing = document.getElementById('typing-indicator');
  if (typing) typing.remove();
}

async function clearChat() {
  chatGeneration++;
  chatDiv.replaceChildren();
  hideTypingIndicator();

  try {
    const res = await fetchWithAuth('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: 'clear context' })
    });
    if (!res.ok) {
      const errorText = await res.text();
      throw new Error(errorText || 'Request failed');
    }
  } catch (err) {
    appendMessage('bot', 'Unable to clear model context: ' + (err.message || 'Unknown error'));
  }
}

function addWelcomeMessage() {
  appendMessage('bot', 'Hi! I\'m your Ollama-powered assistant. Ask me anything.');
}

function setSubmitting(isSubmitting) {
  sendBtn.disabled = isSubmitting;
  sendBtn.textContent = isSubmitting ? 'Thinking...' : 'Send';
  attachmentInput.disabled = isSubmitting;
  removeAttachmentBtn.disabled = isSubmitting;
}

function setAppMode(mode) {
  const isImageMode = mode === 'image';
  chatView.hidden = isImageMode;
  imageView.hidden = !isImageMode;
  clearChatBtn.hidden = isImageMode;
  modeEyebrow.textContent = isImageMode ? 'Image studio' : 'AI assistant';
  modeTitle.textContent = isImageMode ? 'Create an image' : 'Ask anything';
  endpointTag.textContent = isImageMode ? 'POST /api/images' : 'POST /api/chat';
  modeTabs.forEach((tab) => {
    const active = tab.dataset.appMode === mode;
    tab.classList.toggle('is-active', active);
    tab.setAttribute('aria-pressed', String(active));
  });
}

modeTabs.forEach((tab) => {
  tab.addEventListener('click', () => setAppMode(tab.dataset.appMode));
});

function updateImageMode() {
  const mode = document.querySelector('input[name="image-mode"]:checked').value;
  const isTransform = mode === 'transform';
  transformUpload.hidden = !isTransform;
  imageSubmit.textContent = isTransform ? 'Transform photo' : 'Generate image';
  if (!isTransform) {
    imageAttachment.value = '';
    imageAttachmentName.textContent = '';
  }
}

imageModeInputs.forEach((input) => input.addEventListener('change', updateImageMode));

imageAttachment.addEventListener('change', () => {
  imageAttachmentName.textContent = imageAttachment.files[0]?.name || '';
});

async function responseErrorMessage(response) {
  const text = await response.text();
  try {
    const data = JSON.parse(text);
    return data.detail || data.message || data.error || text || 'Request failed';
  } catch {
    return text || 'Request failed';
  }
}

authToggle.addEventListener('click', () => setAuthMode(!registrationMode));

authForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  authError.hidden = true;
  authSubmit.disabled = true;
  const endpoint = registrationMode ? '/api/auth/register' : '/api/auth/login';
  try {
    const response = await fetch(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: authUsername.value, password: authPassword.value })
    });
    if (!response.ok) {
      throw new Error(await responseErrorMessage(response));
    }
    const data = await response.json();
    localStorage.setItem('ollama-jwt', data.token);
    localStorage.setItem('ollama-username', data.username);
    authPassword.value = '';
    showAuthenticatedView(data.username);
  } catch (error) {
    authError.textContent = error.message || 'Authentication failed.';
    authError.hidden = false;
  } finally {
    authSubmit.disabled = false;
  }
});

logoutBtn.addEventListener('click', () => showAuthView());

imageForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const prompt = imagePrompt.value.trim();
  const mode = document.querySelector('input[name="image-mode"]:checked').value;
  const file = imageAttachment.files[0];
  if (!prompt) {
    imageError.textContent = 'Enter a description for the image.';
    imageError.hidden = false;
    return;
  }
  if (mode === 'transform' && !file) {
    imageError.textContent = 'Choose a photo to transform.';
    imageError.hidden = false;
    return;
  }
  if (file && file.size > 10 * 1024 * 1024) {
    imageError.textContent = 'Image must be 10 MB or smaller.';
    imageError.hidden = false;
    return;
  }

  imageError.hidden = true;
  imageResult.hidden = true;
  imageSubmit.disabled = true;
  imageSubmit.textContent = mode === 'transform' ? 'Transforming...' : 'Creating...';
  const body = new FormData();
  body.append('prompt', prompt);
  body.append('mode', mode);
  if (file) body.append('file', file);

  try {
    const response = await fetchWithAuth('/api/images', { method: 'POST', body });
    if (!response.ok) {
      throw new Error(await responseErrorMessage(response));
    }
    const data = await response.json();
    const source = `data:${data.mimeType};base64,${data.imageBase64}`;
    generatedImage.src = source;
    downloadImage.href = source;
    downloadImage.download = data.fileName || 'ollama-chat-art.png';
    imageResult.hidden = false;
  } catch (error) {
    imageError.textContent = error.message || 'Image generation failed.';
    imageError.hidden = false;
  } finally {
    imageSubmit.disabled = false;
    updateImageMode();
  }
});

function clearAttachment() {
  attachmentInput.value = '';
  attachmentPreview.hidden = true;
  attachmentName.textContent = '';
}

attachmentInput.addEventListener('change', () => {
  const file = attachmentInput.files[0];
  if (!file) {
    clearAttachment();
    return;
  }
  attachmentName.textContent = file.name;
  attachmentPreview.hidden = false;
});

removeAttachmentBtn.addEventListener('click', clearAttachment);

messageEl.addEventListener('input', () => {
  messageEl.style.height = 'auto';
  messageEl.style.height = `${Math.min(messageEl.scrollHeight, 180)}px`;
});

clearChatBtn.addEventListener('click', clearChat);

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  const msg = messageEl.value.trim();
  const attachment = attachmentInput.files[0];
  if (!msg && !attachment) return;

  if (/\bclear\s+context\b/i.test(msg)) {
    clearChat();
    messageEl.value = '';
    messageEl.style.height = 'auto';
    clearAttachment();
    messageEl.focus();
    return;
  }

  if (sendBtn.disabled) return;

  appendMessage('user', `${msg || 'Please describe this image.'}${attachment ? `\n📎 ${attachment.name}` : ''}`);
  messageEl.value = '';
  messageEl.style.height = 'auto';
  setSubmitting(true);
  showTypingIndicator();
  const requestGeneration = chatGeneration;
  const body = new FormData();
  body.append('message', msg || 'Please describe this image.');
  if (attachment) body.append('file', attachment);
  clearAttachment();

  try {
    const res = await fetchWithAuth('/api/chat', {
      method: 'POST',
      body
    });

    if (!res.ok) {
      const errText = await res.text();
      throw new Error(errText || 'Request failed');
    }

    const data = await res.json();
    hideTypingIndicator();
    if (requestGeneration !== chatGeneration) return;
    appendMessage('bot', data.reply || '(no reply)');
  } catch (err) {
    hideTypingIndicator();
    if (requestGeneration !== chatGeneration) return;
    appendMessage('bot', 'Error: ' + (err.message || 'Unknown error'));
  } finally {
    setSubmitting(false);
    messageEl.focus();
  }
});

restoreSession();
