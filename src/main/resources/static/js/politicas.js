/** Botões das páginas de políticas: ler os Termos de Uso e abrir as preferências de cookies. */
(function (global) {
  'use strict';
  global.document.addEventListener('click', function (e) {
    var termos = e.target.closest('[data-ler-termos]');
    if (termos && global.UI) { global.UI.lerTermosPlataforma(); return; }
    var cookies = e.target.closest('[data-abrir-cookies]');
    if (cookies && global.Consentimento) { global.Consentimento.abrir(); }
  });
})(window);
