/**
 * Página de detalhe do imóvel como componente.
 *
 * É usada em dois lugares com o MESMO código: na página pública do anúncio
 * (imovel.html) e no "Preview do anúncio" do cadastro, alimentada pelos dados
 * ainda não salvos do formulário. É o que garante que o preview mostre
 * exatamente o que o catálogo vai mostrar.
 *
 * Recebe um objeto no formato do ImovelResponse da API:
 *   { id, titulo, descricao, tipoImovelRotulo, logradouro, bairro, cidade,
 *     metragemQuadrada, numeroQuartos, numeroBanheiros, vagasGaragem,
 *     capacidadeHospedes, valorDiariaBase, comodidades, ativo,
 *     midias: [{tipo, url, miniaturaUrl, capa, duracaoSegundos}],
 *     minimoDiarias, taxaLimpeza }
 */
(function (global) {
  'use strict';

  var PANNELLUM_CSS = 'https://cdnjs.cloudflare.com/ajax/libs/pannellum/2.5.6/pannellum.css';
  var PANNELLUM_JS = 'https://cdnjs.cloudflare.com/ajax/libs/pannellum/2.5.6/pannellum.js';
  var pannellumPronto = null;

  function escapar(texto) {
    var d = document.createElement('div');
    d.textContent = texto == null ? '' : String(texto);
    // innerHTML não escapa aspas; sem isso o texto fecharia um atributo ("...") e injetaria outro.
    return d.innerHTML.replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function moeda(valor) {
    return 'R$ ' + Number(valor || 0).toLocaleString('pt-BR',
      { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  /** O viewer 360 só é baixado quando alguém abre uma foto 360. */
  function carregarPannellum() {
    if (global.pannellum) { return Promise.resolve(); }
    if (pannellumPronto) { return pannellumPronto; }
    pannellumPronto = new Promise(function (resolve, reject) {
      var css = document.createElement('link');
      css.rel = 'stylesheet';
      css.href = PANNELLUM_CSS;
      document.head.appendChild(css);
      var js = document.createElement('script');
      js.src = PANNELLUM_JS;
      js.onload = resolve;
      js.onerror = function () { pannellumPronto = null; reject(new Error('viewer 360 indisponível')); };
      document.head.appendChild(js);
    });
    return pannellumPronto;
  }

  function atributo(icone, valor, rotulo) {
    return '<div class="flex items-center gap-2">' +
             '<i data-lucide="' + icone + '" class="w-4 h-4 text-slate-400"></i>' +
             '<div><div class="text-sm font-bold text-slate-800 leading-none">' + escapar(valor) + '</div>' +
             '<div class="text-[10px] text-slate-500 mt-0.5">' + rotulo + '</div></div>' +
           '</div>';
  }

  function rotuloTipo(imovel) {
    return imovel.tipoImovelRotulo || '—';
  }

  /** Miniatura na faixa da galeria: foto, 360 (selo) ou vídeo (ícone). */
  function miniatura(m, indice) {
    var base = 'galeria-item shrink-0 w-20 h-16 rounded-lg overflow-hidden border-2 border-transparent ' +
               'bg-slate-200 relative focus:outline-none focus:ring-2 focus:ring-blue-500';
    var conteudo;
    if (m.tipo === 'VIDEO') {
      conteudo = '<div class="w-full h-full flex items-center justify-center bg-slate-800 text-white">' +
                   '<i data-lucide="play" class="w-5 h-5"></i></div>';
    } else {
      conteudo = '<img src="' + escapar(m.miniaturaUrl || m.url) + '" alt="" class="w-full h-full object-cover">' +
        (m.tipo === 'FOTO_360'
          ? '<span class="absolute bottom-0.5 left-0.5 text-[9px] font-bold bg-black/70 text-white px-1 rounded">360°</span>'
          : '');
    }
    return '<button type="button" class="' + base + '" data-indice="' + indice + '" ' +
           'aria-label="Mídia ' + (indice + 1) + '">' + conteudo + '</button>';
  }

  /** Seta lateral sobre a midia principal. */
  function seta(id, lado, icone, rotulo) {
    return '<button type="button" id="' + id + '" aria-label="' + rotulo + '" title="' + rotulo + '" ' +
           'class="absolute ' + lado + ' top-1/2 -translate-y-1/2 z-10 w-10 h-10 rounded-full bg-white/90 hover:bg-white ' +
           'text-slate-800 shadow-lg flex items-center justify-center transition focus:outline-none focus:ring-2 ' +
           'focus:ring-blue-500"><i data-lucide="' + icone + '" class="w-5 h-5 pointer-events-none"></i></button>';
  }

  function galeria(midias) {
    if (!midias.length) {
      return '<div class="h-64 sm:h-80 rounded-2xl bg-gradient-to-br from-slate-200 to-slate-300 flex flex-col ' +
             'items-center justify-center text-slate-500 border border-slate-200">' +
             '<i data-lucide="image-off" class="w-8 h-8 mb-2 text-slate-400"></i>' +
             '<span class="text-xs font-semibold">Fotos ainda não cadastradas</span></div>';
    }
    // As setas ficam fora de #galeriaPrincipal porque o conteudo dele e recriado a cada troca de midia.
    return '<div class="relative">' +
             '<div id="galeriaPrincipal" class="h-64 sm:h-[26rem] rounded-2xl bg-slate-900 border border-slate-200 ' +
             'overflow-hidden relative"></div>' +
             (midias.length > 1
               ? seta('galeriaAnterior', 'left-3', 'chevron-left', 'Mídia anterior') +
                 seta('galeriaProxima', 'right-3', 'chevron-right', 'Próxima mídia') +
                 '<span id="galeriaContador" aria-live="polite" class="absolute top-3 right-3 z-10 text-[10px] font-bold ' +
                 'bg-black/70 text-white px-2 py-1 rounded pointer-events-none"></span>'
               : '') +
           '</div>' +
           '<div id="galeriaFaixa" class="flex gap-2 overflow-x-auto mt-3 pb-1">' +
             midias.map(miniatura).join('') +
           '</div>';
  }

  /**
   * Unico canal de contato com o gestor e o Chat Locanas. O botao exige login (visitante
   * e levado ao login e volta para esta pagina) e o servidor so o libera enquanto o
   * anuncio esta publicado (esta pagina so existe para anuncios no catalogo).
   */
  function blocoContato(imovel, opcoes) {
    if (opcoes.gestor) { return ''; } // o gestor nao conversa consigo mesmo
    if (opcoes.preview) {
      return '<p class="text-[10px] text-slate-400 text-center mt-3">O botão "Conversar com o anfitrião" (Chat Locanas) aparece aqui para clientes logados.</p>';
    }
    var rotulo = '<i data-lucide="message-circle" class="w-4 h-4"></i> Conversar com o anfitrião no Chat Locanas';
    if (!opcoes.logado) {
      var destino = '/login.html?redirectTo=' + encodeURIComponent(location.pathname + location.search);
      return '<a href="' + destino + '" id="btnChat" class="mt-3 flex items-center justify-center gap-2 w-full border ' +
             'border-blue-600 text-blue-700 hover:bg-blue-50 font-bold py-2.5 rounded-xl text-sm transition">' + rotulo + '</a>' +
             '<p class="text-[10px] text-slate-400 text-center mt-1.5">Entre para falar com o anfitrião.</p>';
    }
    return '<button type="button" id="btnChat" class="mt-3 flex items-center justify-center gap-2 w-full border ' +
           'border-blue-600 text-blue-700 hover:bg-blue-50 font-bold py-2.5 rounded-xl text-sm transition">' + rotulo + '</button>';
  }

  /** HTML completo do detalhe. Depois de inserir no DOM, chame {@link ativar}. */
  function montar(imovel, opcoes) {
    opcoes = opcoes || {};
    var midias = imovel.midias || [];
    var via = global.ImovelCard ? ImovelCard.apenasLogradouro(imovel.logradouro) : (imovel.logradouro || '');
    var local = [imovel.bairro, imovel.cidade].filter(Boolean).join(' • ');

    var attrs = '';
    if (imovel.metragemQuadrada != null && imovel.metragemQuadrada !== '') {
      attrs += atributo('scaling', imovel.metragemQuadrada + ' m²', 'Área útil');
    }
    if (imovel.numeroQuartos != null && imovel.numeroQuartos !== '') {
      attrs += atributo('bed-double', imovel.numeroQuartos, 'Quartos');
    }
    if (imovel.numeroBanheiros != null && imovel.numeroBanheiros !== '') {
      attrs += atributo('bath', imovel.numeroBanheiros, 'Banheiros');
    }
    if (imovel.vagasGaragem != null && imovel.vagasGaragem > 0) {
      attrs += atributo('car-front', imovel.vagasGaragem, 'Vagas de garagem');
    }
    if (imovel.capacidadeHospedes != null && imovel.capacidadeHospedes !== '') {
      attrs += atributo('users', imovel.capacidadeHospedes, 'Limite de hóspedes');
    }

    var minimo = Number(imovel.minimoDiarias) || 1;
    var taxa = Number(imovel.taxaLimpeza) || 0;
    var comodidades = imovel.comodidades || [];
    var blocoComodidades = comodidades.length === 0 ? '' :
      '<section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">' +
        '<h3 class="text-sm font-bold text-slate-800 mb-4">Comodidades</h3>' +
        '<div class="grid grid-cols-2 sm:grid-cols-3 gap-3">' +
          comodidades.map(function (c) {
            return '<div class="flex items-center gap-2 text-xs text-slate-700">' +
                   '<i data-lucide="check" class="w-3.5 h-3.5 text-emerald-600"></i>' + escapar(c) + '</div>';
          }).join('') +
        '</div></section>';

    var temPreco = imovel.valorDiariaBase != null && imovel.valorDiariaBase !== '';
    var botaoReserva = '';
    if (opcoes.preview) {
      botaoReserva = '<p class="mt-4 text-[11px] text-center text-slate-500 bg-slate-50 border border-slate-200 ' +
                     'rounded-lg p-2">Pré-visualização: as ações ficam ativas no anúncio publicado.</p>';
    } else if (opcoes.gestor) {
      botaoReserva = '<button type="button" id="btnReservar" class="w-full mt-4 bg-blue-600 hover:bg-blue-700 ' +
                     'text-white font-bold py-2.5 rounded-xl shadow-sm text-sm transition">Registrar reserva</button>';
    } else if (opcoes.logado) {
      botaoReserva = '<button type="button" id="btnReservarCliente" class="w-full mt-4 bg-blue-600 hover:bg-blue-700 ' +
                     'text-white font-bold py-2.5 rounded-xl shadow-sm text-sm transition">Reservar</button>';
    } else {
      botaoReserva = '<a href="/login.html?redirectTo=' + encodeURIComponent(location.pathname + location.search) + '" id="btnReservarCliente" ' +
                     'class="block text-center w-full mt-4 bg-blue-600 hover:bg-blue-700 text-white font-bold py-2.5 rounded-xl shadow-sm text-sm transition">Entre para reservar</a>';
    }

    return '' +
      '<section class="mb-6">' + galeria(midias) + '</section>' +
      '<div class="grid grid-cols-1 lg:grid-cols-[1fr_360px] gap-6 items-start">' +
        '<div class="space-y-5">' +
          '<section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">' +
            '<div class="flex flex-wrap items-center gap-2 mb-3">' +
              '<span class="text-[10px] uppercase tracking-wide font-bold text-blue-800 bg-blue-50 px-2.5 py-1 rounded">' +
                escapar(rotuloTipo(imovel)) + '</span>' +
              '<span class="text-[10px] font-semibold px-2.5 py-1 rounded ' +
                (imovel.ativo === false ? 'bg-slate-200 text-slate-600' : 'bg-emerald-100 text-emerald-700') + '">' +
                (imovel.ativo === false ? 'Inativo' : 'Disponível') + '</span>' +
              // No preview o anuncio ainda nao tem endereco publico para compartilhar.
              (!opcoes.preview && global.Compartilhar ? global.Compartilhar.montar(imovel) : '') +
            '</div>' +
            '<h2 class="text-2xl font-bold text-slate-900 leading-tight">' + escapar(imovel.titulo || 'Título do anúncio') + '</h2>' +
            '<p class="flex items-center gap-1.5 text-sm text-slate-500 mt-1.5">' +
              '<i data-lucide="map-pin" class="w-4 h-4 text-slate-400"></i>' +
              '<span>' + escapar([via, local].filter(Boolean).join(', ')) + '</span></p>' +
            '<div class="flex flex-wrap items-center gap-x-6 gap-y-3 mt-5 pt-5 border-t border-slate-100">' + attrs + '</div>' +
          '</section>' +
          '<section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">' +
            '<h3 class="text-sm font-bold text-slate-800 mb-2">Descrição do imóvel</h3>' +
            '<p class="text-sm text-slate-600 leading-relaxed whitespace-pre-line">' +
              escapar(imovel.descricao || 'Este imóvel ainda não possui descrição cadastrada.') + '</p>' +
          '</section>' +
          blocoComodidades +
        '</div>' +
        '<aside class="lg:sticky lg:top-24"><div class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5">' +
          '<div class="flex items-baseline gap-1.5">' +
            '<span class="text-2xl font-extrabold text-slate-900">' + (temPreco ? moeda(imovel.valorDiariaBase) : 'Preço a definir') + '</span>' +
            (temPreco ? '<span class="text-xs text-slate-400 font-medium">/ noite</span>' : '') + '</div>' +
          '<p class="text-[11px] text-slate-500 mt-1">Diária base • limite de ' + escapar(imovel.capacidadeHospedes || '?') + ' hóspedes</p>' +
          '<ul class="text-[11px] text-slate-600 mt-2 space-y-0.5" id="regrasReserva">' +
            '<li>Mínimo de <b>' + minimo + (minimo === 1 ? ' diária' : ' diárias') + '</b> por reserva</li>' +
            '<li>Taxa de limpeza: <b>' + (taxa > 0 ? moeda(taxa) + '</b> (cobrada uma vez por reserva)' : 'sem taxa</b>') + '</li>' +
          '</ul>' +
          '<div id="politicaResumo" class="mt-2 text-[10px] text-slate-500 leading-relaxed">' +
            (opcoes.preview ? 'A política de cancelamento (reembolso integral até 2 dias antes do check-in) aparece aqui no anúncio publicado.' : '') + '</div>' +
          '<div class="grid grid-cols-2 gap-2 mt-4">' +
            '<label class="block"><span class="text-[10px] font-semibold text-slate-500">Check-in</span>' +
              '<input type="date" id="dataCheckin" class="w-full mt-1 p-2 border border-slate-300 rounded-lg text-xs ' +
              'focus:outline-none focus:ring-2 focus:ring-blue-500"></label>' +
            '<label class="block"><span class="text-[10px] font-semibold text-slate-500">Check-out</span>' +
              '<input type="date" id="dataCheckout" class="w-full mt-1 p-2 border border-slate-300 rounded-lg text-xs ' +
              'focus:outline-none focus:ring-2 focus:ring-blue-500"></label>' +
          '</div>' +
          '<label class="block mt-2"><span class="text-[10px] font-semibold text-slate-500">Hóspedes</span>' +
            '<input type="number" id="numHospedes" min="1" max="' + escapar(imovel.capacidadeHospedes || 1) + '" value="1" ' +
            'class="w-full mt-1 p-2 border border-slate-300 rounded-lg text-xs focus:outline-none focus:ring-2 focus:ring-blue-500"></label>' +
          '<div id="resumo" class="hidden mt-4 pt-4 border-t border-slate-100 space-y-1.5">' +
            '<div class="flex justify-between text-xs text-slate-600"><span id="resumoLinha"></span>' +
              '<span id="resumoSubtotal" class="font-semibold text-slate-800"></span></div>' +
            '<div id="resumoLimpezaLinha" class="flex justify-between text-xs text-slate-600"><span>Taxa de limpeza</span>' +
              '<span id="resumoLimpeza" class="font-semibold text-slate-800"></span></div>' +
            '<div class="flex justify-between text-sm font-bold text-slate-900 pt-1.5 border-t border-slate-100">' +
              '<span>Total</span><span id="resumoTotal"></span></div>' +
          '</div>' +
          '<p id="avisoSidebar" class="text-[10px] text-slate-400 text-center mt-2">Escolha as datas para ver o total.</p>' +
          botaoReserva +
          blocoContato(imovel, opcoes) +
        '</div></aside>' +
      '</div>';
  }

  /** Liga a galeria, o viewer 360 e o cálculo do total. `raiz` é o elemento onde o HTML foi inserido. */
  function ativar(raiz, imovel, opcoes) {
    opcoes = opcoes || {};
    var midias = imovel.midias || [];
    var principal = raiz.querySelector('#galeriaPrincipal');
    var viewer = null;
    var atual = 0;

    function limparViewer() {
      if (viewer && viewer.destroy) { try { viewer.destroy(); } catch (e) { /* ignorado */ } }
      viewer = null;
    }

    function mostrar(indice) {
      var m = midias[indice];
      if (!m || !principal) { return; }
      limparViewer();
      atual = indice;
      raiz.querySelectorAll('.galeria-item').forEach(function (b) {
        var marcado = Number(b.dataset.indice) === indice;
        b.classList.toggle('border-blue-600', marcado);
        b.classList.toggle('border-transparent', !marcado);
        if (marcado) { revelarMiniatura(b); }
      });
      var contador = raiz.querySelector('#galeriaContador');
      if (contador) { contador.textContent = (indice + 1) + ' / ' + midias.length; }

      if (m.tipo === 'VIDEO') {
        // Sem autoplay e sem som automatico; so carrega o necessario (preload leve + poster). HLS onde o
        // navegador reproduz nativamente (Safari/iOS); nos demais, o MP4 otimizado para streaming (faststart).
        // Nao usamos biblioteca de HLS: o MP4 de ate 1:30 cobre os outros navegadores sem dependencia nova.
        var nativoHls = m.hlsUrl && document.createElement('video').canPlayType('application/vnd.apple.mpegurl');
        principal.innerHTML = '<video controls playsinline preload="metadata" class="w-full h-full bg-black"' +
          (m.posterUrl ? ' poster="' + escapar(m.posterUrl) + '"' : '') + ' src="' + escapar(nativoHls ? m.hlsUrl : m.url) + '"></video>';
      } else if (m.tipo === 'FOTO_360') {
        principal.innerHTML = '<div id="visor360" class="w-full h-full"></div>' +
          '<span class="absolute top-3 left-3 text-[10px] font-bold bg-black/70 text-white px-2 py-1 rounded z-10">' +
          '360° • arraste para olhar ao redor</span>';
        carregarPannellum().then(function () {
          viewer = global.pannellum.viewer('visor360', {
            type: 'equirectangular', panorama: m.url, autoLoad: true, showControls: true, compass: false
          });
        }).catch(function () {
          principal.innerHTML = '<img src="' + escapar(m.url) + '" alt="" class="w-full h-full object-contain">';
        });
      } else {
        // Fundo: a propria foto desfocada, que se move no paralaxe; a foto da frente fica inteira e parada.
        principal.innerHTML = '<img data-fundo src="' + escapar(m.url) + '" alt="" aria-hidden="true" ' +
          'class="absolute inset-0 w-full h-full object-cover pointer-events-none" ' +
          'style="filter:blur(14px) brightness(.65);will-change:transform">' +
          '<img src="' + escapar(m.url) + '" alt="' + escapar(imovel.titulo) +
          '" class="relative w-full h-full object-contain">';
        moverFundo();
      }
    }

    var ponteiroX = 0; // posicao do mouse sobre a foto, de -0.5 a 0.5

    function semMovimento() {
      return document.documentElement.classList.contains('a11y-sem-animacao') ||
             !!(global.matchMedia && global.matchMedia('(prefers-reduced-motion: reduce)').matches);
    }

    /** Paralaxe: o fundo acompanha a rolagem e o mouse numa velocidade diferente da foto. */
    function moverFundo() {
      var fundo = principal && principal.querySelector('[data-fundo]');
      if (!fundo) { return; }
      var x = 0, y = 0;
      if (!semMovimento()) {
        // Limites menores que a folga criada pelo scale, para a borda do fundo nunca aparecer.
        y = Math.max(-60, Math.min(60, (96 - principal.getBoundingClientRect().top) * 0.35));
        x = ponteiroX * -60;
      }
      fundo.style.transform = 'translate3d(' + x + 'px,' + y + 'px,0) scale(1.4)';
    }

    /** Rola so a faixa de miniaturas (scrollIntoView moveria a pagina inteira). */
    function revelarMiniatura(b) {
      var faixa = b.parentNode;
      var f = faixa.getBoundingClientRect(), m = b.getBoundingClientRect();
      if (m.left < f.left) { faixa.scrollLeft -= f.left - m.left; }
      else if (m.right > f.right) { faixa.scrollLeft += m.right - f.right; }
    }

    /** Anda `passo` posicoes, voltando ao comeco depois da ultima midia. */
    function avancar(passo) {
      mostrar((atual + passo + midias.length) % midias.length);
    }

    function aoTeclar(e) {
      if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') { return; }
      if (e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) { return; }
      // Campos, video e visor 360 ja usam as setas; com modal aberto ou galeria oculta nao ha o que trocar.
      if (e.target.closest && e.target.closest('input, textarea, select, video, [contenteditable="true"], #visor360')) { return; }
      if (document.querySelector('[aria-modal="true"]:not(.hidden)') || !principal.getClientRects().length) { return; }
      e.preventDefault();
      avancar(e.key === 'ArrowLeft' ? -1 : 1);
    }

    raiz.querySelectorAll('.galeria-item').forEach(function (b) {
      b.addEventListener('click', function () { mostrar(Number(b.dataset.indice)); });
    });
    if (midias.length > 1 && principal) {
      raiz.querySelector('#galeriaAnterior').addEventListener('click', function () { avancar(-1); });
      raiz.querySelector('#galeriaProxima').addEventListener('click', function () { avancar(1); });
      document.addEventListener('keydown', aoTeclar);
    }
    if (principal) {
      global.addEventListener('scroll', moverFundo, { passive: true });
      principal.addEventListener('mousemove', function (e) {
        var r = principal.getBoundingClientRect();
        ponteiroX = (e.clientX - r.left) / r.width - 0.5;
        moverFundo();
      });
      principal.addEventListener('mouseleave', function () { ponteiroX = 0; moverFundo(); });
    }
    if (midias.length) {
      var capa = midias.findIndex(function (m) { return m.capa; });
      mostrar(capa >= 0 ? capa : 0);
    }

    var faixas = [];
    function indisponivel(ini, fim) {
      // noites [ini, fim) que caem em alguma faixa indisponivel (inclusiva nas duas pontas)
      return faixas.some(function (f) { return ini <= f.fim && fim > f.inicio; });
    }

    function recalcular() {
      var ini = raiz.querySelector('#dataCheckin').value;
      var fim = raiz.querySelector('#dataCheckout').value;
      var hospedes = Number(raiz.querySelector('#numHospedes').value) || 0;
      var resumo = raiz.querySelector('#resumo');
      var aviso = raiz.querySelector('#avisoSidebar');
      var preco = Number(imovel.valorDiariaBase);
      var minimo = Number(imovel.minimoDiarias) || 1;
      var taxa = Number(imovel.taxaLimpeza) || 0;
      var limite = Number(imovel.capacidadeHospedes) || 0;
      function erro(texto) {
        resumo.classList.add('hidden');
        aviso.innerText = texto;
        aviso.className = 'text-[10px] text-rose-600 text-center mt-2 font-semibold';
      }
      if (!ini || !fim || isNaN(preco) || imovel.valorDiariaBase == null) { resumo.classList.add('hidden'); return; }
      var noites = Math.round((new Date(fim) - new Date(ini)) / 86400000);
      if (noites <= 0) { return erro('O check-out deve ser posterior ao check-in.'); }
      if (indisponivel(ini, fim)) { return erro('Estas datas estão indisponíveis para este imóvel.'); }
      if (noites < minimo) { return erro('Este imóvel exige no mínimo ' + minimo + (minimo === 1 ? ' diária.' : ' diárias.')); }
      if (hospedes < 1) { return erro('Informe ao menos 1 hóspede.'); }
      if (limite && hospedes > limite) { return erro('Este imóvel aceita no máximo ' + limite + ' hóspedes.'); }
      raiz.querySelector('#resumoLinha').innerText = moeda(preco) + ' x ' + noites + (noites === 1 ? ' noite' : ' noites');
      raiz.querySelector('#resumoSubtotal').innerText = moeda(preco * noites);
      raiz.querySelector('#resumoLimpezaLinha').classList.toggle('hidden', !(taxa > 0));
      raiz.querySelector('#resumoLimpeza').innerText = moeda(taxa);
      raiz.querySelector('#resumoTotal').innerText = moeda(preco * noites + taxa);
      resumo.classList.remove('hidden');
      aviso.innerText = 'Valor estimado (diárias + taxa de limpeza). O total final é confirmado ao reservar.';
      aviso.className = 'text-[10px] text-slate-400 text-center mt-2';
    }
    raiz.querySelector('#dataCheckin').addEventListener('change', recalcular);
    raiz.querySelector('#dataCheckout').addEventListener('change', recalcular);
    raiz.querySelector('#numHospedes').addEventListener('input', recalcular);

    var btn = raiz.querySelector('#btnReservar');
    if (btn && opcoes.aoRegistrarReserva) {
      btn.addEventListener('click', function () {
        opcoes.aoRegistrarReserva({
          checkin: raiz.querySelector('#dataCheckin').value,
          checkout: raiz.querySelector('#dataCheckout').value,
          hospedes: Number(raiz.querySelector('#numHospedes').value) || 1
        });
      });
    }

    if (!opcoes.preview && !opcoes.gestor && imovel.id && global.Api) {
      global.Api.get('/api/config/agora', { ignorar401: true }).then(function (a) {
        var de = a.hoje, p = de.split('-'), ate = (Number(p[0]) + 1) + '-' + p[1] + '-' + p[2]; // ate 1 ano (o servidor limita a janela)
        return global.Api.get('/api/imoveis/' + imovel.id + '/indisponibilidade?de=' + de + '&ate=' + ate, { ignorar401: true });
      }).then(function (f) { faixas = f || []; recalcular(); }).catch(function () { /* sem faixas: o servidor valida de qualquer forma */ });
      var alvoPolitica = raiz.querySelector('#politicaResumo');
      if (alvoPolitica && global.Reservar) { global.Reservar.resumoDaPolitica(alvoPolitica); }
    }
    var btnReservarCliente = raiz.querySelector('#btnReservarCliente');
    if (btnReservarCliente && btnReservarCliente.tagName === 'BUTTON' && global.Reservar) {
      btnReservarCliente.addEventListener('click', function () {
        global.Reservar.iniciar(imovel, {
          checkin: raiz.querySelector('#dataCheckin').value,
          checkout: raiz.querySelector('#dataCheckout').value,
          hospedes: Number(raiz.querySelector('#numHospedes').value) || 1
        });
      });
    }

    var desligarCompartilhar = global.Compartilhar ? global.Compartilhar.ativar(raiz, imovel) : null;

    var btnChat = raiz.querySelector('#btnChat');
    if (btnChat && btnChat.tagName === 'BUTTON' && opcoes.aoAbrirChat) {
      btnChat.addEventListener('click', function () { opcoes.aoAbrirChat(); });
    }

    if (global.lucide) { global.lucide.createIcons(); }
    return {
      destruir: function () {
        document.removeEventListener('keydown', aoTeclar);
        global.removeEventListener('scroll', moverFundo);
        if (desligarCompartilhar) { desligarCompartilhar(); }
        limparViewer();
      }
    };
  }

  global.ImovelDetalhe = { montar: montar, ativar: ativar, escapar: escapar, moeda: moeda };
})(window);
