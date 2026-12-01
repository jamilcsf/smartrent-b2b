/**
 * Aba "Simulador": o gestor muda diária e ocupação mês a mês e vê o faturamento do ano (diária × noites),
 * ao lado da mesma conta feita com os valores de referência. É só aritmética no navegador: nada é gravado e
 * nenhum preço muda.
 *
 * Essa conta NÃO é o faturamento típico do mercado (a mediana publicada) e fica bem acima dele; por isso a
 * mediana aparece sempre junto, com a explicação.
 */
(function (global) {
  'use strict';

  var MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];
  var DIARIA_MAXIMA = 100000;

  /** Número dentro de [0, maximo]; vazio ou inválido vale 0. */
  function limitar(valor, maximo) {
    var n = Number(valor);
    if (!isFinite(n) || n < 0) { return 0; }
    return Math.min(n, maximo);
  }

  /** Dias do mês "2026-12". */
  function diasDoMes(anoMes) {
    var p = anoMes.split('-');
    return new Date(Date.UTC(Number(p[0]), Number(p[1]), 0)).getUTCDate();
  }

  /**
   * @param linhas [{mes: "2026-12", diaria, ocupacao}]
   * @return {meses: [{mes, noites, receita}], noites, receita}; noites = dias do mês × ocupação, arredondado.
   */
  function calcular(linhas) {
    var meses = linhas.map(function (l) {
      var noites = Math.round(diasDoMes(l.mes) * limitar(l.ocupacao, 100) / 100);
      return { mes: l.mes, noites: noites, receita: Math.round(limitar(l.diaria, DIARIA_MAXIMA) * noites * 100) / 100 };
    });
    return {
      meses: meses,
      noites: meses.reduce(function (s, m) { return s + m.noites; }, 0),
      receita: Math.round(meses.reduce(function (s, m) { return s + m.receita; }, 0) * 100) / 100
    };
  }

  // ------------------------------------------------------------------ tela

  var S = { previsao: null, grafico: null, pedido: 0, carregou: false };

  function $(id) { return document.getElementById(id); }
  function esc(t) { return global.UI.escapar(t); }
  function reais(v) { return 'R$ ' + Math.round(v).toLocaleString('pt-BR'); }
  function rotulo(anoMes) {
    var p = anoMes.split('-');
    return MESES[Number(p[1]) - 1] + '/' + p[0].slice(2);
  }

  function referencia() {
    return S.previsao.meses.map(function (m) { return { mes: m.mes, diaria: m.provavel.diaria, ocupacao: m.provavel.ocupacao }; });
  }

  function digitadas() {
    return S.previsao.meses.map(function (m) {
      return {
        mes: m.mes,
        diaria: document.querySelector('[data-sim-diaria="' + m.mes + '"]').value,
        ocupacao: document.querySelector('[data-sim-ocupacao="' + m.mes + '"]').value
      };
    });
  }

  function campo(tipo, mes, valor, maximo, descricao) {
    return '<input type="number" inputmode="decimal" min="0" max="' + maximo + '" step="1" data-sim-' + tipo + '="' + mes + '" value="' + valor +
      '" aria-label="' + descricao + ' em ' + rotulo(mes) + '" class="w-24 bg-slate-50 border border-slate-300 rounded-lg p-1.5 text-right">';
  }

  function montarTabela() {
    $('simTabela').innerHTML = '<thead class="text-slate-500 border-b border-slate-200"><tr>' +
      ['Mês', 'Sua diária (R$)', 'Sua ocupação (%)', 'Noites', 'Seu faturamento', 'Mesma conta com a referência', 'Típico do mercado'].map(function (c, i) {
        return '<th scope="col" class="p-2 font-semibold ' + (i ? '' : 'text-left') + '">' + c + '</th>';
      }).join('') + '</tr></thead><tbody class="divide-y divide-slate-100">' +
      referencia().map(function (l) {
        return '<tr><th scope="row" class="p-2 text-left font-semibold text-slate-700 whitespace-nowrap">' + rotulo(l.mes) + '</th>' +
          '<td class="p-2">' + campo('diaria', l.mes, Math.round(l.diaria), DIARIA_MAXIMA, 'Diária') + '</td>' +
          '<td class="p-2">' + campo('ocupacao', l.mes, Math.round(l.ocupacao), 100, 'Ocupação') + '</td>' +
          '<td class="p-2" data-sim-noites="' + l.mes + '"></td>' +
          '<td class="p-2 font-bold text-slate-900 whitespace-nowrap" data-sim-receita="' + l.mes + '"></td>' +
          '<td class="p-2 whitespace-nowrap" data-sim-ref="' + l.mes + '"></td>' +
          '<td class="p-2 whitespace-nowrap" data-sim-tipico="' + l.mes + '"></td></tr>';
      }).join('') + '</tbody>';
  }

  function cartao(titulo, valor, nota) {
    return '<div class="bg-white border border-slate-200 rounded-2xl shadow-sm p-4"><p class="text-[11px] font-semibold text-slate-500">' + titulo +
      '</p><p class="kpi-valor text-xl font-extrabold text-slate-900 mt-1">' + valor + '</p><p class="text-[10px] text-slate-500 mt-0.5">' + nota + '</p></div>';
  }

  function atualizar() {
    var meu = calcular(digitadas());
    // A referência usa a mesma conta, com os valores arredondados que aparecem nos campos.
    var ref = calcular(referencia().map(function (l) { return { mes: l.mes, diaria: Math.round(l.diaria), ocupacao: Math.round(l.ocupacao) }; }));
    meu.meses.forEach(function (m, i) {
      document.querySelector('[data-sim-noites="' + m.mes + '"]').innerText = m.noites;
      document.querySelector('[data-sim-receita="' + m.mes + '"]').innerText = reais(m.receita);
      document.querySelector('[data-sim-ref="' + m.mes + '"]').innerText = reais(ref.meses[i].receita);
      document.querySelector('[data-sim-tipico="' + m.mes + '"]').innerText = '≈ ' + reais(S.previsao.meses[i].provavel.faturamento);
    });
    var dif = meu.receita - ref.receita;
    var tipico = S.previsao.faturamentoTotal.provavel;
    var comparacao = ref.receita
      ? (dif >= 0 ? '+' : '−') + reais(Math.abs(dif)) + ' (' + Math.abs(dif / ref.receita * 100).toFixed(1).replace('.', ',') + '%) contra a mesma conta'
      : '';
    $('simCartoes').innerHTML =
      cartao('Seu cenário em 12 meses', reais(meu.receita), meu.noites + ' noites · ' + comparacao) +
      cartao('Mesma conta com a referência', '≈ ' + reais(ref.receita), 'diária e ocupação de referência: ' + ref.noites + ' noites') +
      cartao('Faturamento típico do mercado', '≈ ' + reais(tipico), 'mediana dos anúncios deste tamanho, cenário provável');
    $('simAlerta').innerText = tipico && ref.receita > tipico
      ? 'Atenção: a conta diária × noites fica ' + Math.round((ref.receita / tipico - 1) * 100) + '% acima do faturamento típico, mesmo com os valores de referência. ' +
        'A ocupação da fonte considera só as noites abertas para reserva (aqui contam todos os dias do mês), a diária é uma média e o faturamento típico é o do anúncio do meio. ' +
        'Use a simulação para comparar cenários entre si, não como previsão de receita.'
      : 'Esta conta não é uma previsão de receita: use-a para comparar cenários entre si.';

    var dados = [
      { label: 'Seu cenário', data: meu.meses.map(function (m) { return m.receita; }), backgroundColor: '#2a78d6', borderRadius: 4, order: 2 },
      { label: 'Mesma conta com a referência', data: ref.meses.map(function (m) { return m.receita; }), backgroundColor: '#eb6834', borderRadius: 4, order: 2 },
      { label: 'Típico do mercado', type: 'line', data: S.previsao.meses.map(function (m) { return m.provavel.faturamento; }),
        borderColor: '#4a3aa7', backgroundColor: '#4a3aa7', borderWidth: 2, borderDash: [4, 3], pointRadius: 3, order: 1 }
    ];
    if (S.grafico) {
      S.grafico.data.labels = meu.meses.map(function (m) { return rotulo(m.mes); });
      S.grafico.data.datasets.forEach(function (d, i) { d.data = dados[i].data; });
      S.grafico.update();
      return;
    }
    S.grafico = new Chart($('grSimulador'), {
      type: 'bar',
      data: { labels: meu.meses.map(function (m) { return rotulo(m.mes); }), datasets: dados },
      options: {
        responsive: true, maintainAspectRatio: false, interaction: { mode: 'index', intersect: false },
        plugins: { tooltip: { callbacks: { label: function (c) { return c.dataset.label + ': ' + reais(c.parsed.y); } } } },
        scales: { x: { grid: { display: false } }, y: { beginAtZero: true, grid: { color: '#e2e8f0' } } }
      }
    });
  }

  function avisar(texto) {
    $('simConteudo').classList.add('hidden');
    $('simAviso').innerText = texto;
    $('simAviso').classList.remove('hidden');
  }

  async function carregarImovel() {
    var id = $('simImovel').value;
    if (!id) { return; }
    var pedido = ++S.pedido;
    try {
      var r = await Api.get('/api/gestor/mercado/previsao?imovelId=' + encodeURIComponent(id) + '&estrategia=MERCADO');
      if (pedido !== S.pedido) { return; }
      if (!r.disponivel) { avisar(r.motivo); return; }
      S.previsao = r;
      $('simAviso').classList.add('hidden');
      $('simConteudo').classList.remove('hidden');
      $('simPrecoAtual').disabled = r.diariaAtual == null;
      $('simPrecoAtual').title = r.diariaAtual == null ? 'Este imóvel ainda não tem preço' : '';
      $('simTipico').innerText = 'Referência para ' + r.grupo + '.' + (r.tipoAproximado ? ' Aproximada para este tipo de imóvel: a fonte cobre apartamentos e casas.' : '');
      montarTabela();
      atualizar();
    } catch (e) {
      if (pedido === S.pedido) { avisar('Não foi possível carregar a referência: ' + e.message); }
    }
  }

  async function abrir() {
    if (S.carregou) { return; }
    S.carregou = true;
    $('simImovel').addEventListener('change', carregarImovel);
    $('simTabela').addEventListener('input', atualizar);
    $('simPrecoAtual').addEventListener('click', function () {
      if (!S.previsao || S.previsao.diariaAtual == null) { return; }
      document.querySelectorAll('[data-sim-diaria]').forEach(function (c) { c.value = Math.round(S.previsao.diariaAtual); });
      atualizar();
    });
    $('simRestaurar').addEventListener('click', function () { if (S.previsao) { montarTabela(); atualizar(); } });
    try {
      var imoveis = await Api.get('/api/gestor/imoveis');
      if (!imoveis.length) { avisar('Você ainda não tem imóveis. Crie um anúncio no Painel do Gestor para simular.'); return; }
      $('simImovel').innerHTML = imoveis.map(function (a) {
        var local = a.dados.bairro ? ' (' + a.dados.bairro + ')' : '';
        return '<option value="' + a.id + '">' + esc((a.dados.titulo || 'Imóvel ' + a.id) + local) + '</option>';
      }).join('');
      var pedido = Number(new URLSearchParams(location.search).get('imovel'));
      var preferido = imoveis.filter(function (a) { return a.id === pedido; })[0] ||
        imoveis.filter(function (a) { return /canasvieiras/i.test(a.dados.bairro || ''); })[0] || imoveis[0];
      $('simImovel').value = String(preferido.id);
      await carregarImovel();
    } catch (e) {
      S.carregou = false;
      avisar('Não foi possível carregar seus imóveis: ' + e.message);
    }
  }

  global.Simulador = { calcular: calcular, abrir: abrir };
})(typeof window === 'undefined' ? globalThis : window);
