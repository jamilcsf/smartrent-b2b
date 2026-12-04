/**
 * Botao de acessibilidade, "pular para o conteudo" e transicao suave entre paginas.
 *
 * Boas praticas aplicadas: botao e painel operaveis so por teclado (Tab, Enter/Espaco, Esc),
 * foco movido para o painel ao abrir e devolvido ao botao ao fechar, aria-expanded/aria-pressed,
 * alvos de toque de pelo menos 44px, anuncio das mudancas para leitores de tela, respeito a
 * prefers-reduced-motion e preferencias lembradas neste aparelho (localStorage, opcional).
 * O texto cresce pela raiz (rem); tamanhos fixos em px nao acompanham.
 */
(function (global) {
  'use strict';

  var CHAVE = 'smartrent.a11y';
  var PADRAO = { tamanho: 100, contraste: false, links: false, espacamento: false, fonte: false, semAnimacao: false, ocultar: false, pos: null };
  var MARGEM = 12; // px entre o botao e a borda da tela
  var TAMANHOS = [90, 100, 112, 125, 150];
  var html = document.documentElement;
  var prefs = Object.assign({}, PADRAO);

  function ler() {
    try {
      var salvo = JSON.parse(global.localStorage.getItem(CHAVE) || 'null');
      if (salvo && typeof salvo === 'object') { prefs = Object.assign({}, PADRAO, salvo); }
    } catch (e) { /* sem armazenamento: segue com o padrao */ }
  }

  function gravar() {
    try { global.localStorage.setItem(CHAVE, JSON.stringify(prefs)); } catch (e) { /* ignora */ }
  }

  function aplicar() {
    if (TAMANHOS.indexOf(prefs.tamanho) === -1) { prefs.tamanho = 100; }
    html.style.fontSize = prefs.tamanho === 100 ? '' : prefs.tamanho + '%';
    html.classList.toggle('a11y-contraste', !!prefs.contraste);
    html.classList.toggle('a11y-links', !!prefs.links);
    html.classList.toggle('a11y-espacamento', !!prefs.espacamento);
    html.classList.toggle('a11y-fonte-legivel', !!prefs.fonte);
    html.classList.toggle('a11y-sem-animacao', !!prefs.semAnimacao);
  }

  // Aplica ja, antes do primeiro desenho, para a pagina nao "piscar" no tamanho errado.
  ler();
  aplicar();

  function garantirCss() {
    if (document.querySelector('link[href$="acessibilidade.css"]')) { return; }
    var l = document.createElement('link');
    l.rel = 'stylesheet';
    l.href = '/css/acessibilidade.css';
    document.head.appendChild(l);
  }
  garantirCss();

  function reduzirMovimento() {
    return prefs.semAnimacao || (global.matchMedia && global.matchMedia('(prefers-reduced-motion: reduce)').matches);
  }

  // ---------------------------------------------------------------- transicao entre paginas
  function interceptarLinks() {
    document.addEventListener('click', function (e) {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) { return; }
      var a = e.target.closest && e.target.closest('a[href]');
      if (!a || a.target === '_blank' || a.hasAttribute('download')) { return; }
      var url;
      try { url = new URL(a.href, location.href); } catch (err) { return; }
      if (url.origin !== location.origin || url.protocol.indexOf('http') !== 0) { return; }
      if (url.pathname === location.pathname && url.search === location.search) { return; } // ancora ou mesma pagina
      if (reduzirMovimento()) { return; }
      e.preventDefault();
      document.body.classList.add('sr-saindo');
      setTimeout(function () { location.href = url.href; }, 100);
    });
    // Voltar pelo historico pode restaurar a pagina ja "apagada".
    global.addEventListener('pageshow', function () { document.body.classList.remove('sr-saindo'); });
  }

  // ---------------------------------------------------------------- pular para o conteudo
  function pularParaConteudo() {
    var alvo = document.querySelector('main, #conteudo, .container');
    if (!alvo) { return; }
    if (!alvo.id) { alvo.id = 'conteudo-principal'; }
    alvo.setAttribute('tabindex', '-1');
    var a = document.createElement('a');
    a.className = 'a11y-pular';
    a.href = '#' + alvo.id;
    a.textContent = 'Pular para o conteúdo';
    a.addEventListener('click', function (e) {
      e.preventDefault();
      alvo.focus();
      alvo.scrollIntoView();
    });
    document.body.insertBefore(a, document.body.firstChild);
  }

  // ---------------------------------------------------------------- painel
  var botao, painel, aviso;

  var ICONE = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
    '<circle cx="12" cy="4.5" r="2"/><path d="M5 8.5l7 1.5 7-1.5"/><path d="M12 10v5"/><path d="M8.5 21l3.5-6 3.5 6"/></svg>';

  var CHAVES = [
    ['contraste', 'Alto contraste', 'Texto e bordas mais escuros.'],
    ['links', 'Destacar links', 'Sublinha e realça os links.'],
    ['espacamento', 'Espaçar o texto', 'Mais espaço entre letras, palavras e linhas.'],
    ['fonte', 'Fonte mais legível', 'Troca a fonte por uma de leitura simples.'],
    ['semAnimacao', 'Reduzir animações', 'Remove movimentos e transições.']
  ];

  function anunciar(texto) {
    aviso.textContent = '';
    setTimeout(function () { aviso.textContent = texto; }, 30);
  }

  function montarPainel() {
    botao = document.createElement('button');
    botao.type = 'button';
    botao.id = 'a11yBotao';
    botao.setAttribute('aria-label', 'Acessibilidade');
    botao.setAttribute('aria-haspopup', 'dialog');
    botao.setAttribute('aria-expanded', 'false');
    botao.setAttribute('aria-controls', 'a11yPainel');
    botao.title = 'Acessibilidade';
    botao.innerHTML = ICONE;

    painel = document.createElement('div');
    painel.id = 'a11yPainel';
    painel.setAttribute('role', 'dialog');
    painel.setAttribute('aria-labelledby', 'a11yTitulo');
    painel.hidden = true;

    var h = '<h2 id="a11yTitulo">Acessibilidade' +
      '<button type="button" class="a11y-fechar" data-a11y="fechar" aria-label="Fechar painel de acessibilidade">&times;</button></h2>' +
      '<div class="a11y-linha"><span id="a11yRotuloTam">Tamanho do texto</span>' +
      '<span class="a11y-tam" role="group" aria-labelledby="a11yRotuloTam">' +
      '<button type="button" class="a11y-btn" data-a11y="menos" aria-label="Diminuir o texto">A−</button>' +
      '<output id="a11yTam" aria-live="polite"></output>' +
      '<button type="button" class="a11y-btn" data-a11y="mais" aria-label="Aumentar o texto">A+</button></span></div>';
    CHAVES.forEach(function (c) {
      h += '<div class="a11y-linha"><span id="a11yR-' + c[0] + '">' + c[1] + '</span>' +
        '<button type="button" class="a11y-chave" data-a11y="' + c[0] + '" role="switch" aria-pressed="false" aria-labelledby="a11yR-' + c[0] +
        '" title="' + c[2] + '"></button></div>';
    });
    h += '<div class="a11y-linha a11y-coluna"><span id="a11yRotuloPos">Posição do botão</span>' +
      '<span class="a11y-cantos" role="group" aria-labelledby="a11yRotuloPos">' +
      '<button type="button" class="a11y-btn" data-a11y="canto" data-x="0" data-y="0" aria-label="Mover para o canto superior esquerdo">↖</button>' +
      '<button type="button" class="a11y-btn" data-a11y="canto" data-x="1" data-y="0" aria-label="Mover para o canto superior direito">↗</button>' +
      '<button type="button" class="a11y-btn" data-a11y="canto" data-x="0" data-y="1" aria-label="Mover para o canto inferior esquerdo">↙</button>' +
      '<button type="button" class="a11y-btn" data-a11y="canto" data-x="1" data-y="1" aria-label="Mover para o canto inferior direito">↘</button></span></div>' +
      '<button type="button" class="a11y-btn a11y-reiniciar" data-a11y="reiniciar">Restaurar padrão</button>' +
      '<button type="button" class="a11y-btn a11y-ocultar" data-a11y="ocultar">Ocultar este botão</button>' +
      '<p class="a11y-nota">Arraste o botão para qualquer lugar (ou use Shift + setas). Suas escolhas ficam salvas neste aparelho. ' +
      'Para trazê-lo de volta depois: Meu perfil → Acessibilidade.</p>';
    painel.innerHTML = h;

    aviso = document.createElement('div');
    aviso.className = 'a11y-so-leitor';
    aviso.setAttribute('role', 'status');
    aviso.setAttribute('aria-live', 'polite');

    document.body.appendChild(painel);
    document.body.appendChild(botao);
    document.body.appendChild(aviso);

    botao.hidden = !!prefs.ocultar;
    botao.title = 'Acessibilidade (arraste para mover)';
    posicionar();
    ativarArrasto();
    botao.addEventListener('click', function () {
      if (suprimirClique) { return; }
      alternar(painel.hidden);
    });
    global.addEventListener('resize', function () { posicionar(); });
    document.addEventListener('consentimento:faixa', function () { posicionar(); });
    painel.addEventListener('click', aoClicarNoPainel);
    painel.addEventListener('keydown', aoTeclarNoPainel);
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && !painel.hidden) { alternar(false); }
    });
    document.addEventListener('click', function (e) {
      if (!painel.hidden && !painel.contains(e.target) && !botao.contains(e.target)) { alternar(false, true); }
    });
    atualizarPainel();
  }

  // ---------------------------------------------------------------- posicao do botao (arrastavel)
  var suprimirClique = false;

  function tamanhoBotao() { return botao.offsetWidth || 48; }

  /** Aplica a posicao salva (fracoes 0..1 da area livre) ou o canto inferior esquerdo padrao. */
  function posicionar() {
    if (!botao) { return; }
    var t = tamanhoBotao();
    var livreX = Math.max(0, global.innerWidth - t - 2 * MARGEM);
    var faixa = global.Consentimento ? global.Consentimento.alturaFaixa() : 0; // o botao sobe junto com a faixa de cookies
    var livreY = Math.max(0, global.innerHeight - faixa - t - 2 * MARGEM);
    var pos = prefs.pos || { x: 0, y: 1 };
    botao.style.left = (MARGEM + Math.min(1, Math.max(0, pos.x)) * livreX) + 'px';
    botao.style.top = (MARGEM + Math.min(1, Math.max(0, pos.y)) * livreY) + 'px';
    botao.style.bottom = 'auto';
    posicionarPainel();
  }

  function fixarPosicao(esq, topo) {
    var t = tamanhoBotao();
    var livreX = Math.max(1, global.innerWidth - t - 2 * MARGEM);
    var livreY = Math.max(1, global.innerHeight - t - 2 * MARGEM);
    prefs.pos = { x: Math.min(1, Math.max(0, (esq - MARGEM) / livreX)), y: Math.min(1, Math.max(0, (topo - MARGEM) / livreY)) };
    gravar();
    posicionar();
  }

  /** O painel abre para o lado da tela que tem mais espaco, junto do botao. */
  function posicionarPainel() {
    if (!painel || painel.hidden) { return; }
    var r = botao.getBoundingClientRect();
    var vw = global.innerWidth;
    var vh = global.innerHeight;
    var largura = painel.offsetWidth;
    var acima = (r.top + r.height / 2) > vh / 2;
    painel.style.left = Math.max(MARGEM, Math.min(r.left, vw - largura - MARGEM)) + 'px';
    if (acima) {
      painel.style.top = 'auto';
      painel.style.bottom = (vh - r.top + 8) + 'px';
      painel.style.maxHeight = Math.max(160, r.top - 8 - MARGEM) + 'px';
    } else {
      painel.style.bottom = 'auto';
      painel.style.top = (r.bottom + 8) + 'px';
      painel.style.maxHeight = Math.max(160, vh - r.bottom - 8 - MARGEM) + 'px';
    }
  }

  function ativarArrasto() {
    var a = null;
    botao.addEventListener('pointerdown', function (e) {
      if (e.button !== 0) { return; }
      var r = botao.getBoundingClientRect();
      a = { id: e.pointerId, x0: e.clientX, y0: e.clientY, l: r.left, t: r.top, moveu: false };
      botao.setPointerCapture(e.pointerId);
    });
    botao.addEventListener('pointermove', function (e) {
      if (!a || e.pointerId !== a.id) { return; }
      var dx = e.clientX - a.x0;
      var dy = e.clientY - a.y0;
      if (!a.moveu && Math.hypot(dx, dy) < 6) { return; }
      if (!a.moveu) { a.moveu = true; botao.classList.add('a11y-arrastando'); if (!painel.hidden) { alternar(false, true); } }
      var t = tamanhoBotao();
      botao.style.left = Math.min(global.innerWidth - t - MARGEM, Math.max(MARGEM, a.l + dx)) + 'px';
      botao.style.top = Math.min(global.innerHeight - t - MARGEM, Math.max(MARGEM, a.t + dy)) + 'px';
      botao.style.bottom = 'auto';
    });
    function soltar(e) {
      if (!a || e.pointerId !== a.id) { return; }
      var moveu = a.moveu;
      a = null;
      botao.classList.remove('a11y-arrastando');
      if (moveu) {
        var r = botao.getBoundingClientRect();
        fixarPosicao(r.left, r.top);
        suprimirClique = true; // o "click" que o navegador dispara ao soltar nao deve abrir o painel
        setTimeout(function () { suprimirClique = false; }, 0);
        anunciar('Botão de acessibilidade movido.');
      }
    }
    botao.addEventListener('pointerup', soltar);
    botao.addEventListener('pointercancel', soltar);
    // Teclado: Shift + setas movem o botao de 24 em 24 px.
    botao.addEventListener('keydown', function (e) {
      var passo = { ArrowLeft: [-24, 0], ArrowRight: [24, 0], ArrowUp: [0, -24], ArrowDown: [0, 24] }[e.key];
      if (!e.shiftKey || !passo) { return; }
      e.preventDefault();
      var r = botao.getBoundingClientRect();
      fixarPosicao(r.left + passo[0], r.top + passo[1]);
    });
  }

  // ---------------------------------------------------------------- mostrar / ocultar o botao
  function definirBotaoVisivel(visivel) {
    prefs.ocultar = !visivel;
    gravar();
    if (botao) {
      botao.hidden = !visivel;
      if (!visivel) { painel.hidden = true; botao.setAttribute('aria-expanded', 'false'); }
      else { posicionar(); }
    }
    document.dispatchEvent(new CustomEvent('a11y:botao', { detail: { visivel: visivel } }));
  }

  // Na pagina de perfil: interruptor para trazer o botao de volta.
  function montarControlePerfil() {
    var alvo = document.getElementById('a11yConfigPerfil');
    if (!alvo) { return; }
    alvo.innerHTML = '<div class="a11y-linha" style="border:0;padding:0"><span id="a11yRotuloPerfil" style="font-weight:600">' +
      'Mostrar o botão flutuante de acessibilidade</span>' +
      '<button type="button" class="a11y-chave" role="switch" aria-labelledby="a11yRotuloPerfil" aria-pressed="false"></button></div>';
    var chave = alvo.querySelector('.a11y-chave');
    function sincronizar() { chave.setAttribute('aria-pressed', String(!prefs.ocultar)); }
    chave.addEventListener('click', function () { definirBotaoVisivel(!!prefs.ocultar); sincronizar(); });
    document.addEventListener('a11y:botao', sincronizar);
    sincronizar();
  }

  /** Fade-out curto e remocao do elemento (sem animacao se a pessoa pediu para reduzir). */
  function sair(el, depois) {
    if (!el || !el.isConnected) { if (depois) { depois(); } return; }
    if (reduzirMovimento() || el.classList.contains('sr-sai')) {
      if (!el.classList.contains('sr-sai')) { el.remove(); if (depois) { depois(); } }
      return;
    }
    el.classList.add('sr-sai');
    setTimeout(function () { el.remove(); if (depois) { depois(); } }, 130);
  }

  var fechandoPainel = null;
  function alternar(abrir, semFoco) {
    clearTimeout(fechandoPainel);
    painel.classList.remove('sr-sai');
    if (!abrir && !painel.hidden && !reduzirMovimento()) {
      painel.classList.add('sr-sai');
      fechandoPainel = setTimeout(function () { painel.hidden = true; painel.classList.remove('sr-sai'); }, 130);
    } else {
      painel.hidden = !abrir;
    }
    botao.setAttribute('aria-expanded', String(abrir));
    if (abrir) {
      posicionarPainel();
      painel.querySelector('[data-a11y="mais"]').focus();
    } else if (!semFoco) {
      botao.focus();
    }
  }

  // Foco preso no painel enquanto aberto (Tab/Shift+Tab circulam so entre os controles dele).
  function aoTeclarNoPainel(e) {
    if (e.key !== 'Tab') { return; }
    var itens = painel.querySelectorAll('button:not([disabled])');
    var primeiro = itens[0];
    var ultimo = itens[itens.length - 1];
    if (e.shiftKey && document.activeElement === primeiro) { e.preventDefault(); ultimo.focus(); }
    else if (!e.shiftKey && document.activeElement === ultimo) { e.preventDefault(); primeiro.focus(); }
  }

  function atualizarPainel() {
    painel.querySelector('#a11yTam').textContent = prefs.tamanho + '%';
    painel.querySelector('[data-a11y="menos"]').disabled = prefs.tamanho === TAMANHOS[0];
    painel.querySelector('[data-a11y="mais"]').disabled = prefs.tamanho === TAMANHOS[TAMANHOS.length - 1];
    CHAVES.forEach(function (c) {
      painel.querySelector('[data-a11y="' + c[0] + '"]').setAttribute('aria-pressed', String(!!prefs[c[0]]));
    });
  }

  function aoClicarNoPainel(e) {
    var el = e.target.closest('[data-a11y]');
    if (!el) { return; }
    var acao = el.dataset.a11y;
    var foco = el;
    if (acao === 'fechar') { alternar(false); return; }
    if (acao === 'canto') {
      prefs.pos = { x: Number(el.dataset.x), y: Number(el.dataset.y) };
      gravar();
      posicionar();
      anunciar('Botão movido.');
      return;
    }
    if (acao === 'ocultar') {
      // Dois passos para nao ocultar sem querer.
      if (el.dataset.confirma !== '1') {
        el.dataset.confirma = '1';
        el.textContent = 'Toque de novo para confirmar';
        anunciar('Toque de novo para ocultar o botão.');
        setTimeout(function () { el.dataset.confirma = ''; el.textContent = 'Ocultar este botão'; }, 4000);
        return;
      }
      el.dataset.confirma = '';
      el.textContent = 'Ocultar este botão';
      definirBotaoVisivel(false);
      var msg = 'Botão de acessibilidade ocultado. Para trazê-lo de volta: Meu perfil → Acessibilidade.';
      if (global.UI && global.UI.toast) { global.UI.toast(msg, 'aviso'); } else { anunciar(msg); }
      return;
    }
    if (acao === 'mais' || acao === 'menos') {
      var i = TAMANHOS.indexOf(prefs.tamanho) + (acao === 'mais' ? 1 : -1);
      prefs.tamanho = TAMANHOS[Math.max(0, Math.min(TAMANHOS.length - 1, i))];
      anunciar('Tamanho do texto: ' + prefs.tamanho + '%');
    } else if (acao === 'reiniciar') {
      prefs = Object.assign({}, PADRAO, { ocultar: prefs.ocultar });
      posicionar();
      anunciar('Preferências de acessibilidade restauradas.');
    } else {
      prefs[acao] = !prefs[acao];
      var c = CHAVES.filter(function (x) { return x[0] === acao; })[0];
      anunciar(c[1] + (prefs[acao] ? ' ativado.' : ' desativado.'));
    }
    aplicar();
    gravar();
    atualizarPainel();
    // O botao de tamanho pode ter ficado desabilitado (limite): o foco vai para o par.
    if (foco.disabled) { painel.querySelector(acao === 'mais' ? '[data-a11y="menos"]' : '[data-a11y="mais"]').focus(); }
  }

  function iniciar() {
    if (document.getElementById('a11yBotao')) { return; }
    pularParaConteudo();
    montarPainel();
    montarControlePerfil();
    interceptarLinks();
  }

  if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', iniciar); } else { iniciar(); }

  global.Acessibilidade = {
    sair: sair,
    preferencias: function () { return Object.assign({}, prefs); },
    botaoVisivel: function () { return !prefs.ocultar; },
    mostrarBotao: function (v) { definirBotaoVisivel(v !== false); }
  };
})(window);
