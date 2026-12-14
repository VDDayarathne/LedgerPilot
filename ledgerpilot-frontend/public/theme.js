try {
  document.documentElement.dataset.theme = localStorage.getItem('ledgerpilot-theme') ||
    (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light')
} catch { /* Storage may be unavailable in private contexts. */ }
