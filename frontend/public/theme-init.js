// Apply the saved theme before first paint to avoid a flash of the wrong theme.
(function () {
  try {
    var saved = JSON.parse(localStorage.getItem('dayora-theme') || '{}');
    var t = (saved.state && saved.state.theme) || 'light';
    // Older saved copies (before version 1) only meant "follow the device": start those in light mode.
    if (saved.version !== 1 && t === 'system') t = 'light';
    var dark = t === 'dark' || (t === 'system' && window.matchMedia('(prefers-color-scheme: dark)').matches);
    if (dark) document.documentElement.classList.add('dark');
  } catch (e) {}
})();
