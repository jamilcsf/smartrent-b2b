/**
 * Tela "Mercado": painel de Canasvieiras e previsão de 12 meses por imóvel (o simulador está em simulador.js).
 *
 * Os números vêm prontos do servidor (GET /api/gestor/mercado e /previsao); aqui só há apresentação.
 * Valor lido do gráfico do relatório ou derivado por cálculo leva "≈". Nada é gravado.
 */
(function (global) {
  'use strict';

  var MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];
  // Paleta conferida para daltonismo e contraste em fundo branco; o traço diferencia as séries sem depender da cor.
  var AZUL = '#2a78d6';
  var LARANJA = '#eb6834';
  var VIOLETA = '#4a3aa7';
  var CINZA = '#64748b';
  var ESTILO_ANO = { 2023: { cor: VIOLETA, traco: [6, 4] }, 2025: { cor: AZUL, traco: [] }, 2026: { cor: LARANJA, traco: [2, 3] } };

  var ABAS = ['mercado', 'previsao', 'simulador'];
  var graficos = {};
  var carregouImoveis = false;
  var pedidoPrevisao = 0;

  function $(id) { return document.getElementById(id); }
  function esc(t) { return global.UI.escapar(t); }
  function numero(v, casas) {
    return Number(v).toLocaleString('pt-BR', { minimumFractionDigits: casas || 0, maximumFractionDigits: casas || 0 });
  }
  function reais(v) { return v == null ? '—' : 'R$ ' + numero(v); }
  function pct(v) { return v == null ? '—' : numero(v, 1) + '%'; }
  function sinal(v, unidade) { return (Number(v) > 0 ? '+' : (Number(v) < 0 ? '−' : '')) + numero(Math.abs(v), 1) + unidade; }
  /** Valor da série: "≈" quando não foi publicado como número no relatório. */
  function marcado(v, origem, formato) { return v == null ? '—' : (origem === 'PUBLICADO' ? '' : '≈ ') + formato(v); }
  function rotuloMes(ym) {
    var p = ym.split('-');
    return MESES[Number(p[1]) - 1] + '/' + p[0].slice(2);
  }

  function cartao(titulo, valor, nota) {
    return '<div class="bg-white border border-slate-200 rounded-2xl shadow-sm p-4">' +
      '<p class="text-[11px] font-semibold text-slate-500">' + esc(titulo) + '</p>' +
      '<p class="kpi-valor text-xl font-extrabold text-slate-900 mt-1">' + esc(valor) + '</p>' +
      (nota ? '<p class="text-[10px] text-slate-500 mt-0.5">' + esc(nota) + '</p>' : '') + '</div>';
  }

  /** Tabela simples: a primeira coluna é o cabeçalho da linha. Células já escapadas por quem chama. */
  function tabela(id, cabecalho, linhas, destaque) {
    $(id).innerHTML = '<thead class="text-slate-500 border-b border-slate-200"><tr>' +
      cabecalho.map(function (c, i) { return '<th scope="col" class="p-2 font-semibold ' + (i ? '' : 'text-left') + '">' + c + '</th>'; }).join('') +
      '</tr></thead><tbody class="divide-y divide-slate-100">' +
      linhas.map(function (l, n) {
        return '<tr' + (destaque && destaque(n) ? ' class="bg-blue-50 font-bold"' : '') + '>' + l.map(function (c, i) {
          return i ? '<td class="p-2">' + c + '</td>' : '<th scope="row" class="p-2 text-left font-semibold text-slate-700">' + c + '</th>';
        }).join('') + '</tr>';
      }).join('') + '</tbody>';
  }

  function grafico(id, tipo, rotulos, series, formato, eixo) {
    if (graficos[id]) { graficos[id].destroy(); }
    graficos[id] = new Chart($(id), {
      type: tipo,
      data: { labels: rotulos, datasets: series },
      options: {
        responsive: true, maintainAspectRatio: false,
        interaction: { mode: 'index', intersect: false },
        plugins: {
          legend: { display: series.length > 1, labels: { boxWidth: 24, boxHeight: 0, font: { size: 12 } } },
          tooltip: {
            titleFont: { size: 13 }, bodyFont: { size: 13 }, padding: 10,
            callbacks: { label: function (c) { return c.dataset.label + ': ' + formato(c.parsed.y, c); } }
          }
        },
        scales: {
          x: { grid: { display: false }, ticks: { font: { size: 11 }, maxRotation: 45, autoSkip: true } },
          y: Object.assign({ beginAtZero: true, grid: { color: '#e2e8f0' }, ticks: { font: { size: 11 } } }, eixo || {})
        }
      }
    });
  }

  function linhaDe(rotulo, dados, cor, traco) {
    return { label: rotulo, data: dados, borderColor: cor, backgroundColor: cor, borderWidth: 2, borderDash: traco || [],
      pointRadius: 2, pointHoverRadius: 5, tension: 0, spanGaps: false };
  }

  // ------------------------------------------------------------------ Mercado

  function renderMercado(p) {
    var ultimoFechado = p.anuais.filter(function (a) { return !a.parcial; }).pop();
    if (!ultimoFechado) {
      throw new Error('os dados de mercado não estão disponíveis neste ambiente.');
    }
    var posicao = p.bairros.filter(function (b) { return b.nome === 'Canasvieiras'; })[0];
    $('tituloAno').innerText = 'Ano de ' + ultimoFechado.ano + ' (último completo)';
    $('cartoes').innerHTML =
      cartao('Faturamento típico no ano', reais(ultimoFechado.faturamento), 'mediana por anúncio ativo') +
      cartao('Taxa de ocupação', pct(ultimoFechado.ocupacao), 'média do ano') +
      cartao('Diária média', reais(ultimoFechado.diaria), 'sem taxa de limpeza') +
      cartao('Anúncios analisados', numero(ultimoFechado.anuncios), posicao ? posicao.posicao + 'º bairro em faturamento' : '');

    function indicadores(grupo) { return p.indicadores.filter(function (i) { return i.grupo === grupo; }); }
    $('indicadoresMes').innerHTML = indicadores('SETEMBRO_2026').map(function (i) {
      return '<div class="bg-white border border-slate-200 rounded-xl p-3"><dt class="text-[11px] text-slate-500">' + esc(i.rotulo) +
        '</dt><dd class="text-sm font-extrabold text-slate-900 mt-1">' + esc(i.valor) + '</dd></div>';
    }).join('');
    ['VERAO_2025_26', 'FLORIANOPOLIS_2025'].forEach(function (grupo) {
      $(grupo === 'VERAO_2025_26' ? 'indicadoresVerao' : 'indicadoresCidade').innerHTML = indicadores(grupo).map(function (i) {
        return '<div class="flex justify-between gap-3 py-2"><dt class="text-slate-600">' + esc(i.rotulo) +
          '</dt><dd class="font-bold text-slate-900 text-right">' + esc(i.valor) + '</dd></div>';
      }).join('');
    });

    var porAno = {};
    p.serie.forEach(function (l) { (porAno[l.ano] = porAno[l.ano] || {})[l.mes] = l; });
    var anos = Object.keys(porAno).sort();
    var base = porAno[ultimoFechado.ano] || {};
    grafico('grFaturamento', 'bar', MESES, [{
      label: 'Faturamento típico', backgroundColor: AZUL, borderRadius: 4,
      data: MESES.map(function (_, i) { return base[i + 1] ? base[i + 1].faturamento : null; })
    }], reais);
    [['grOcupacao', 'ocupacao', 'origemOcupacao', pct, { max: 100 }], ['grDiaria', 'diaria', 'origemDiaria', reais, null]].forEach(function (g) {
      var series = anos.map(function (ano) {
        var estilo = ESTILO_ANO[ano] || { cor: CINZA, traco: [] };
        var s = linhaDe(ano, MESES.map(function (_, i) { return porAno[ano][i + 1] ? porAno[ano][i + 1][g[1]] : null; }), estilo.cor, estilo.traco);
        s.origens = MESES.map(function (_, i) { return porAno[ano][i + 1] ? porAno[ano][i + 1][g[2]] : null; });
        return s;
      });
      grafico(g[0], 'line', MESES, series, function (v, c) { return marcado(v, c.dataset.origens[c.dataIndex], g[3]); }, g[4]);
    });

    var cab = ['Mês'];
    anos.forEach(function (a) {
      if (Number(a) === ultimoFechado.ano) { cab.push('Faturamento ' + a); }
      cab.push('Ocupação ' + a, 'Diária ' + a);
    });
    tabela('tabelaMensal', cab, MESES.map(function (nome, i) {
      var celulas = [nome];
      anos.forEach(function (a) {
        var l = porAno[a][i + 1] || {};
        if (Number(a) === ultimoFechado.ano) { celulas.push(marcado(l.faturamento, l.origemFaturamento, reais)); }
        celulas.push(marcado(l.ocupacao, l.origemOcupacao, pct), marcado(l.diaria, l.origemDiaria, reais));
      });
      return celulas;
    }));

    var rotulos = { STUDIO_1: 'Studio e 1 quarto', DOIS: '2 quartos', TRES_OU_MAIS: '3 quartos ou mais' };
    tabela('tabelaQuartos', ['Tamanho', 'Ocupação', 'Diária', 'Por mês', 'No ano', 'Anúncios'], p.quartos.map(function (q) {
      return [esc(rotulos[q.grupo] || q.grupo), pct(q.ocupacao), reais(q.diaria), reais(q.faturamentoMensal), reais(q.faturamentoAnual), numero(q.anuncios)];
    }));
    tabela('tabelaAnos', ['Ano', 'Faturamento', 'Ocupação', 'Diária', 'Anúncios'], p.anuais.map(function (a) {
      return [a.ano + (a.parcial ? '*' : ''), reais(a.faturamento), pct(a.ocupacao), reais(a.diaria), numero(a.anuncios)];
    }));
    tabela('tabelaVariacoes', ['Comparação', 'Faturamento', 'Ocupação', 'Diária', 'Anúncios'], p.variacoes.map(function (v) {
      return [esc(v.comparacao), sinal(v.faturamentoPct, '%'), sinal(v.ocupacaoPp, ' p.p.'), sinal(v.diariaPct, '%'), numero(v.anuncios)];
    }));
    tabela('tabelaBairros', ['Bairro', 'Faturamento no ano', 'Ocupação', 'Diária', 'Anúncios'], p.bairros.map(function (b) {
      return [b.posicao + 'º ' + esc(b.nome), reais(b.faturamento), pct(b.ocupacao), reais(b.diaria), numero(b.anuncios)];
    }), function (n) { return p.bairros[n].nome === 'Canasvieiras'; });

    $('rodapeFontes').innerHTML = 'Fontes: ' + p.fontes.map(function (f) {
      var nome = esc(f.autor + ', ' + f.titulo);
      return /^https:\/\//.test(f.url) ? '<a class="underline text-blue-700" target="_blank" rel="noopener noreferrer" href="' + esc(f.url) + '">' + nome + '</a>' : nome;
    }).join(' · ') + '. Detalhes em <a class="underline text-blue-700" href="/metodologia.html">Fontes e metodologia</a>.';
  }

  // ------------------------------------------------------------------ Previsão

  async function carregarImoveis() {
    if (carregouImoveis) { return; }
    carregouImoveis = true;
    try {
      var imoveis = await Api.get('/api/gestor/imoveis');
      if (!imoveis.length) {
        avisar('Você ainda não tem imóveis. Crie um anúncio no Painel do Gestor para ver a previsão.');
        return;
      }
      $('selImovel').innerHTML = imoveis.map(function (a) {
        var local = a.dados.bairro ? ' (' + a.dados.bairro + ')' : '';
        return '<option value="' + a.id + '">' + esc((a.dados.titulo || 'Imóvel ' + a.id) + local) + '</option>';
      }).join('');
      var pedido = Number(new URLSearchParams(location.search).get('imovel'));
      var preferido = imoveis.filter(function (a) { return a.id === pedido; })[0] ||
        imoveis.filter(function (a) { return /canasvieiras/i.test(a.dados.bairro || ''); })[0] || imoveis[0];
      $('selImovel').value = String(preferido.id);
      await carregarPrevisao();
    } catch (e) {
      carregouImoveis = false;
      avisar('Não foi possível carregar seus imóveis: ' + e.message);
    }
  }

  function avisar(texto) {
    $('previsaoConteudo').classList.add('hidden');
    $('previsaoAviso').innerText = texto;
    $('previsaoAviso').classList.remove('hidden');
  }

  async function carregarPrevisao() {
    var id = $('selImovel').value;
    if (!id) { return; }
    var pedido = ++pedidoPrevisao;
    try {
      var r = await Api.get('/api/gestor/mercado/previsao?imovelId=' + encodeURIComponent(id) +
        '&estrategia=' + encodeURIComponent($('selEstrategia').value));
      if (pedido !== pedidoPrevisao) { return; } // resposta antiga: o gestor já trocou a escolha
      if (!r.disponivel) { avisar(r.motivo); return; }
      $('previsaoAviso').classList.add('hidden');
      $('previsaoConteudo').classList.remove('hidden');
      renderPrevisao(r);
    } catch (e) {
      if (pedido === pedidoPrevisao) { avisar('Não foi possível calcular a previsão: ' + e.message); }
    }
  }

  function renderPrevisao(r) {
    $('previsaoResumo').innerHTML = '<b>' + esc(r.titulo) + '</b> · referência para ' + esc(r.grupo) +
      ' · preço atual: <b>' + (r.diariaAtual == null ? 'não definido' : reais(r.diariaAtual) + ' por diária') + '</b>' +
      (r.tipoAproximado ? '<br><span class="text-amber-700">Referência aproximada: a fonte cobre apartamentos e casas.</span>' : '');
    var t = r.faturamentoTotal;
    $('cartoesPrevisao').innerHTML =
      cartao('Conservador', '≈ ' + reais(t.conservador), 'diária de 2025, ocupação em queda') +
      cartao('Provável', '≈ ' + reais(t.provavel), 'tendência de 2026') +
      cartao('Otimista', '≈ ' + reais(t.otimista), 'diária em alta, ocupação de 2025');

    var rotulos = r.meses.map(function (m) { return rotuloMes(m.mes); });
    function valores(cenario, campo) { return r.meses.map(function (m) { return m[cenario][campo]; }); }
    var aproximado = function (v) { return '≈ ' + reais(v); };
    var diarias = [
      linhaDe('Provável e otimista', valores('provavel', 'diaria'), AZUL),
      linhaDe('Conservador', valores('conservador', 'diaria'), LARANJA, [6, 4])
    ];
    if (r.diariaAtual != null) {
      diarias.push(linhaDe('Preço atual', r.meses.map(function () { return r.diariaAtual; }), CINZA, [2, 3]));
    }
    grafico('grPrevisaoDiaria', 'line', rotulos, diarias, aproximado);
    grafico('grPrevisaoFaturamento', 'line', rotulos, [
      linhaDe('Otimista', valores('otimista', 'faturamento'), VIOLETA, [2, 3]),
      linhaDe('Provável', valores('provavel', 'faturamento'), AZUL),
      linhaDe('Conservador', valores('conservador', 'faturamento'), LARANJA, [6, 4])
    ], aproximado);

    var grupos = [['Diária', 'diaria', reais], ['Ocupação', 'ocupacao', pct], ['Faturamento', 'faturamento', reais]];
    var cenarios = [['conservador', 'Conserv.'], ['provavel', 'Provável'], ['otimista', 'Otimista']];
    $('tabelaPrevisao').innerHTML = '<thead class="text-slate-500 border-b border-slate-200"><tr><th scope="col" rowspan="2" class="p-2 text-left">Mês</th>' +
      grupos.map(function (g) { return '<th scope="colgroup" colspan="3" class="p-2 text-center border-l border-slate-200">' + g[0] + '</th>'; }).join('') +
      '</tr><tr>' + grupos.map(function () {
        return cenarios.map(function (c, i) { return '<th scope="col" class="p-2 font-semibold' + (i ? '' : ' border-l border-slate-200') + '">' + c[1] + '</th>'; }).join('');
      }).join('') + '</tr></thead><tbody class="divide-y divide-slate-100">' +
      r.meses.map(function (m) {
        return '<tr><th scope="row" class="p-2 text-left font-semibold text-slate-700 whitespace-nowrap">' + rotuloMes(m.mes) + '</th>' +
          grupos.map(function (g) {
            return cenarios.map(function (c, i) {
              return '<td class="p-2 whitespace-nowrap' + (i ? '' : ' border-l border-slate-200') + (c[0] === 'provavel' ? ' font-bold text-slate-900' : '') + '">' + g[2](m[c[0]][g[1]]) + '</td>';
            }).join('');
          }).join('') + '</tr>';
      }).join('') + '</tbody>';
  }

  // ------------------------------------------------------------------ Página

  function abrirAba(nome) {
    document.querySelectorAll('[data-aba]').forEach(function (b) {
      var ativa = b.dataset.aba === nome;
      b.setAttribute('aria-selected', ativa ? 'true' : 'false');
      b.classList.toggle('border-blue-600', ativa);
      b.classList.toggle('text-blue-700', ativa);
      b.classList.toggle('font-bold', ativa);
      b.classList.toggle('border-transparent', !ativa);
      b.classList.toggle('text-slate-500', !ativa);
    });
    ABAS.forEach(function (a) { $('aba-' + a).classList.toggle('hidden', a !== nome); });
    if (nome === 'previsao') { carregarImoveis(); }
    if (nome === 'simulador') { global.Simulador.abrir(); }
  }

  async function iniciar() {
    // Conveniência de interface; quem protege os dados é o servidor (403).
    if (!global.Auth || !Auth.isGestor()) { location.replace('/imoveis.html'); return; }
    var pedida = new URLSearchParams(location.search).get('aba');
    var aba = ABAS.indexOf(pedida) >= 0 ? pedida : 'mercado';
    global.AlertasMercado.mostrar('alertasMercado');
    document.querySelectorAll('[data-aba]').forEach(function (b) {
      b.addEventListener('click', function () { abrirAba(b.dataset.aba); });
    });
    $('selImovel').addEventListener('change', carregarPrevisao);
    $('selEstrategia').addEventListener('change', carregarPrevisao);
    abrirAba(aba);
    try {
      renderMercado(await Api.get('/api/gestor/mercado'));
    } catch (e) {
      $('erroPagina').innerText = 'Não foi possível carregar o mercado: ' + e.message;
      $('erroPagina').classList.remove('hidden');
    } finally {
      $('carregando').classList.add('hidden');
    }
  }

  document.addEventListener('DOMContentLoaded', iniciar);
})(window);
