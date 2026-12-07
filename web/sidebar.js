(function () {
  if (!document.querySelector('link[href="/theme.css"]')) {
    const link = document.createElement('link');
    link.rel = 'stylesheet';
    link.href = '/theme.css';
    document.head.appendChild(link);
  }
})();