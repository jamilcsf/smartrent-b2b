/**
 * Fontes e metodologia: o texto das regras é fixo; fontes, parâmetros e o teste com o ano em curso vêm do
 * servidor (GET /api/gestor/mercado), para a página nunca divergir dos dados em uso.
 */
(function (global) {
  'use strict';

  function $(id) { return document.getElementById(id); }
  function esc(t) { return global.UI.escapar(t); }
  function numero(v, casas) {
    return Number(v).toLocaleString('pt-BR', { minimumFractionDigits: casas, maximumFractionDigits: casas });
  }
  function sinal(v, unidade) { return (Number(v) > 0 ? '+' : (Number(v) < 0 ? '−' : '')) + numero(Math.abs(v), 1) + unidade; }
  function data(iso) { return iso ? iso.split('-').reverse().join('/') : null; }

  function fonte(f) {
    var detalhes = ['Período: ' + f.periodo];
    if (f.atualizadoEm) { detalhes.push('publicado ou atualizado em ' + data(f.atualizadoEm)); }
    detalhes.push('consultado em ' + data(f.consultadoEm));
    var link = /^https:\/\//.test(f.url)
      ? '<a class="text-blue-700 underline break-all" target="_blank" rel="noopener noreferrer" href="' + esc(f.url) + '">' + esc(f.url) + '</a>'
      : esc(f.url);
    return '<li><p><b>' + esc(f.autor) + '.</b> ' + esc(f.titulo) + '.</p><p class="text-xs text-slate-500">' + esc(detalhes.join(' · ')) +
      '</p><p class="text-xs">' + link + '</p><p class="text-xs text-slate-600 mt-1">' + esc(f.ressalva) + '</p></li>';
  }

  function render(p) {
    $('listaFontes').innerHTML = p.fontes.map(fonte).join('');

    var base = p.anuais.filter(function (a) { return !a.parcial; }).pop();
    if (base) {
      var meses = p.serie.filter(function (l) { return l.ano === base.ano && l.ocupacao != null; });
      if (meses.length === 12) {
        var media = meses.reduce(function (s, l) { return s + Number(l.ocupacao); }, 0) / 12;
        $('notaOcupacao').innerText = 'A média simples das ocupações mensais de ' + base.ano + ' é ' + numero(media, 1) +
          '%, e o relatório publica ' + numero(base.ocupacao, 1) + '% para o ano (o cálculo anual da fonte pondera de outra forma). ' +
          'A aplicação mostra o valor publicado e não recalcula o ano a partir dos meses.';
      }
    }

    var t = p.variacoes[p.variacoes.length - 1];
    if (t) {
      $('tendencia').innerText = 'Tendência usada (' + t.comparacao + ', ' + t.anuncios + ' anúncios comparados): diária ' +
        sinal(t.diariaPct, '%') + ', ocupação ' + sinal(t.ocupacaoPp, ' pontos percentuais') + ' e faturamento ' + sinal(t.faturamentoPct, '%') + '.';
    }

    var r = p.retrospectivo;
    if (!r) {
      $('textoRetrospectivo').innerText = 'Sem meses suficientes para comparar.';
      return;
    }
    $('textoRetrospectivo').innerText = 'Erro médio nos ' + r.meses + ' meses fechados de 2026, comparando cada forma de prever ' +
      'com o que o relatório mostra (todos os tamanhos juntos). Quanto menor, melhor.';
    $('tabelaRetrospectivo').innerHTML = '<thead class="text-slate-500 border-b border-slate-200"><tr><th class="p-2 text-left">Forma de prever</th>' +
      '<th class="p-2">Erro da diária</th><th class="p-2">Erro da ocupação</th></tr></thead><tbody class="divide-y divide-slate-100">' +
      [['Repetir 2025', r.repetirAnoAnterior], ['Cenário provável', r.cenarioProvavel]].map(function (l) {
        return '<tr><th class="p-2 text-left">' + l[0] + '</th><td class="p-2">' + numero(l[1].diariaPct, 1) + '%</td><td class="p-2">' +
          numero(l[1].ocupacaoPp, 1) + ' p.p.</td></tr>';
      }).join('') + '</tbody>';
  }

  document.addEventListener('DOMContentLoaded', async function () {
    // Conveniência de interface; quem protege os dados é o servidor (403).
    if (!global.Auth || !Auth.isGestor()) { location.replace('/imoveis.html'); return; }
    try {
      render(await Api.get('/api/gestor/mercado'));
    } catch (e) {
      $('erroPagina').innerText = 'Não foi possível carregar as fontes: ' + e.message;
      $('erroPagina').classList.remove('hidden');
    }
  });
})(window);
