(function () {
  // Se abriu a página direto fora do container fixo, redireciona para /app
  if (window.self === window.top) {
    window.location.href = '/app';
    return;
  }

  // Esconde a sidebar interna (pois a sidebar fixa já está no /app)
  const sidebar = document.querySelector('.sidebar');
  if (sidebar) sidebar.style.display = 'none';

  // Se estiver na tela de perfil, avisa o container fixo quando a foto mudar
  const inputFoto = document.getElementById('inputFoto');
  if (inputFoto) {
    inputFoto.addEventListener('change', () => {
      setTimeout(() => window.parent.postMessage('fotoAtualizada', '*'), 200);
    });
  }
})();