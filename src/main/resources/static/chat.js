const form = document.getElementById('chat-form');
const chatDiv = document.getElementById('chat');
const messageEl = document.getElementById('message');
const sendBtn = document.getElementById('send-btn');
const themeToggle = document.getElementById('theme-toggle');
const clearChatBtn = document.getElementById('clear-chat-btn');
const themeLabel = themeToggle.querySelector('.theme-label');
const themeIcon = themeToggle.querySelector('.theme-icon');
let chatGeneration = 0;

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

function clearChat() {
  chatGeneration++;
  chatDiv.replaceChildren();
  hideTypingIndicator();
}

function addWelcomeMessage() {
  appendMessage('bot', 'Hi! I\'m your Ollama-powered assistant. Ask me anything.');
}

function setSubmitting(isSubmitting) {
  sendBtn.disabled = isSubmitting;
  sendBtn.textContent = isSubmitting ? 'Thinking...' : 'Send';
}

messageEl.addEventListener('input', () => {
  messageEl.style.height = 'auto';
  messageEl.style.height = `${Math.min(messageEl.scrollHeight, 180)}px`;
});

clearChatBtn.addEventListener('click', clearChat);

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  const msg = messageEl.value.trim();
  if (!msg) return;

  if (/\bclear\s+context\b/i.test(msg)) {
    clearChat();
    messageEl.value = '';
    messageEl.style.height = 'auto';
    messageEl.focus();
    return;
  }

  if (sendBtn.disabled) return;

  appendMessage('user', msg);
  messageEl.value = '';
  messageEl.style.height = 'auto';
  setSubmitting(true);
  showTypingIndicator();
  const requestGeneration = chatGeneration;

  try {
    const res = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: msg })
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

addWelcomeMessage();
