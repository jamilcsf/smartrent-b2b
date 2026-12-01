/**
 * Faixa de avisos de mercado (alta temporada chegando, diária muito fora da referência), usada na página
 * Mercado e no Painel do Gestor. Os avisos vêm calculados do servidor (GET /api/gestor/mercado/alertas);
 * falha aqui nunca derruba a página.
 */
(function (global) {
  'use strict';

  var ICONE = { ALTA_TEMPORADA: 'sun', DIARIA_ABAIXO: 'arrow-down-circle', DIARIA_ACIMA: 'arrow-up-circle' };

  function esc(t) { return global.UI.escapar(t); }

  function aviso(a) {
    // Só link interno da própria área de mercado.
    var link = /^\/mercado\.html(\?|$)/.test(a.link || '') ? a.link : '/mercado.html';
    return '<div role="note" class="flex items-start gap-3 p-3 rounded-xl bg-amber-50 border border-amber-200 text-amber-900">' +
      '<i data-lucide="' + (ICONE[a.tipo] || 'bell') + '" class="w-4 h-4 shrink-0 mt-0.5" aria-hidden="true"></i>' +
      '<p class="text-xs flex-1 min-w-0"><b>' + esc(a.titulo) + '.</b> ' + esc(a.mensagem) +
      ' <a class="font-bold underline whitespace-nowrap" href="' + esc(link) + '">Ver previsão</a></p></div>';
  }

  async function mostrar(idDoElemento) {
    var caixa = document.getElementById(idDoElemento);
    if (!caixa) { return; }
    try {
      var lista = await Api.get('/api/gestor/mercado/alertas');
      caixa.innerHTML = lista.map(aviso).join('');
      caixa.classList.toggle('hidden', lista.length === 0);
      if (global.lucide) { global.lucide.createIcons(); }
    } catch (e) {
      caixa.classList.add('hidden');
    }
  }

  global.AlertasMercado = { mostrar: mostrar };
})(window);
