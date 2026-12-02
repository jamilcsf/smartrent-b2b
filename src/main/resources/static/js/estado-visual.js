/**
 * Estados visuais do SmartRent: carregando e erro, com a arte propria do site
 * (o predio do logotipo, animado). Sem dependencias; o CSS fica em
 * /css/estado-visual.css, carregado por este script se a pagina nao o incluiu.
 *
 *   EstadoVisual.carregando(el, 'Carregando imoveis...')
 *   EstadoVisual.erro(el, { titulo, mensagem, status, aoTentar })
 *
 * Ajustes automaticos (a pagina nao precisa chamar nada):
 *  - todo #carregando / [data-ev-carregando] vira a cena animada, mantendo o
 *    texto original e a logica que o esconde depois;
 *  - #erroPagina, #mensagemErro e #listaErro, quando a pagina os exibe com uma
 *    mensagem de falha, viram a cena de erro com botao "Tentar de novo".
 */
(function (global) {
  'use strict';

  var DEMORA_MS = 7000; // depois disso, avisa que o servidor pode estar acordando

  function garantirCss() {
    if (document.querySelector('link[href$="estado-visual.css"]')) { return; }
    var l = document.createElement('link');
    l.rel = 'stylesheet';
    l.href = '/css/estado-visual.css';
    document.head.appendChild(l);
  }

  function esc(t) {
    return String(t == null ? '' : t).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }

  // 3 colunas x 3 linhas de janelas; --i define a ordem em serpentina.
  var COLS = [92, 116, 140];
  var LINHAS = [54, 76, 98];
  var ORDEM = [0, 1, 2, 5, 4, 3, 6, 7, 8];

  function janelas(comErro) {
    var h = '';
    LINHAS.forEach(function (y, r) {
      COLS.forEach(function (x, c) {
        var n = r * 3 + c;
        var extra = comErro && n === 4 ? ' pisca' : '';
        h += '<rect class="ev-janela-base" x="' + x + '" y="' + y + '" width="14" height="14" rx="3"/>' +
             '<rect class="ev-janela-luz' + extra + '" style="--i:' + ORDEM.indexOf(n) + '" x="' + x +
             '" y="' + y + '" width="14" height="14" rx="3"/>';
      });
    });
    return h;
  }

  function laterais() {
    return '<rect class="ev-predio-lado2" x="48" y="92" width="32" height="58" rx="5"/>' +
           '<rect class="ev-predio-lado" x="160" y="76" width="36" height="74" rx="5"/>' +
           '<g fill="#fff" opacity=".75">' +
           '<rect x="56" y="102" width="6" height="6" rx="1.5"/><rect x="66" y="102" width="6" height="6" rx="1.5"/>' +
           '<rect x="56" y="116" width="6" height="6" rx="1.5"/><rect x="66" y="116" width="6" height="6" rx="1.5"/>' +
           '<rect x="168" y="86" width="6" height="6" rx="1.5"/><rect x="182" y="86" width="6" height="6" rx="1.5"/>' +
           '<rect x="168" y="100" width="6" height="6" rx="1.5"/><rect x="182" y="100" width="6" height="6" rx="1.5"/>' +
           '<rect x="168" y="114" width="6" height="6" rx="1.5"/><rect x="182" y="114" width="6" height="6" rx="1.5"/></g>';
  }

  function predio(comErro) {
    return '<rect class="ev-predio" x="80" y="40" width="80" height="110" rx="8"/>' +
           '<line class="ev-antena" x1="120" y1="40" x2="120" y2="24"/>' +
           '<circle class="ev-antena-ponto" cx="120" cy="21" r="4"/>' +
           janelas(comErro) +
           '<rect class="ev-porta" x="110" y="124" width="20" height="26" rx="4"/>';
  }

  function arteCarregando() {
    return '<svg class="ev-arte" viewBox="0 0 240 180" role="img" aria-label="Carregando">' +
      '<ellipse class="ev-nuvem a" cx="58" cy="38" rx="24" ry="8"/><ellipse class="ev-nuvem b" cx="190" cy="52" rx="20" ry="7"/>' +
      '<ellipse class="ev-sombra" cx="120" cy="156" rx="62" ry="6"/>' +
      '<line class="ev-chao" x1="28" y1="152" x2="212" y2="152"/>' +
      '<g class="ev-grupo">' + laterais() + predio(false) +
      '<path class="ev-onda" d="M108 10 q12 -10 24 0"/><path class="ev-onda b" d="M100 2 q20 -16 40 0"/></g></svg>';
  }

  function arteErro(selo) {
    return '<svg class="ev-arte" viewBox="0 0 240 180" role="img" aria-label="Algo deu errado">' +
      '<ellipse class="ev-nuvem a" cx="62" cy="38" rx="24" ry="8"/><ellipse class="ev-nuvem" cx="192" cy="50" rx="18" ry="6"/>' +
      '<ellipse class="ev-sombra" cx="120" cy="156" rx="62" ry="6"/>' +
      '<line class="ev-chao" x1="28" y1="152" x2="212" y2="152"/>' +
      '<g class="ev-grupo">' + laterais() + predio(true) + '</g>' +
      // cabo solto: sai do predio da direita e termina em um plugue no ar
      '<path class="ev-cabo" d="M196 150 C204 166 188 172 172 168"/>' +
      '<rect class="ev-plug" x="160" y="163" width="14" height="10" rx="3" transform="rotate(-14 167 168)"/>' +
      '<g transform="translate(150 160)"><line class="ev-fagulha" x1="0" y1="0" x2="-8" y2="-8"/>' +
      '<line class="ev-fagulha b" x1="0" y1="0" x2="-10" y2="2"/><line class="ev-fagulha c" x1="0" y1="0" x2="-4" y2="-12"/></g>' +
      '<g><circle class="ev-selo" cx="172" cy="38" r="15"/><text class="ev-selo-texto" x="172" y="45">' + esc(selo || '!') + '</text></g></svg>';
  }

  function pontos() { return '<span class="ev-pontos" aria-hidden="true"><i></i><i></i><i></i></span>'; }

  var temporizadores = new WeakMap();

  function parar(el) {
    var t = temporizadores.get(el);
    if (t) { clearTimeout(t); temporizadores.delete(el); }
  }

  /** Mostra a cena de carregamento dentro de `el` (e o exibe, se estava escondido). */
  function carregando(el, texto) {
    if (!el) { return; }
    garantirCss();
    parar(el);
    el.classList.remove('hidden');
    el.removeAttribute('hidden');
    el.innerHTML = '<div class="ev ev-carregando" role="status" aria-live="polite">' + arteCarregando() +
      '<p class="ev-titulo">' + esc(texto || 'Carregando') + pontos() + '</p>' +
      '<p class="ev-dica" hidden>O servidor estava em repouso e está acordando. Pode levar cerca de um minuto na primeira visita; já vai carregar.</p></div>';
    var dica = el.querySelector('.ev-dica');
    temporizadores.set(el, setTimeout(function () {
      // Se a cena foi trocada ou escondida, nao ha o que avisar.
      if (el.isConnected && !el.classList.contains('hidden') && dica.isConnected) { dica.hidden = false; }
    }, DEMORA_MS));
  }

  function classificar(o) {
    var s = o.status;
    if (s === 0) {
      return { titulo: 'Sem conexão com o servidor', selo: '!',
        texto: 'Não conseguimos falar com o SmartRent agora. Confira sua internet; se estiver tudo certo, o servidor pode estar acordando.' };
    }
    if (s === 404) { return { titulo: 'Não encontramos isso', selo: '?', texto: null }; }
    if (s === 403) { return { titulo: 'Acesso não permitido', selo: '!', texto: null }; }
    if (s >= 500) { return { titulo: 'O servidor tropeçou', selo: '!', texto: 'Algo deu errado do nosso lado. Tente de novo em instantes.' }; }
    return { titulo: 'Não foi possível carregar', selo: '!', texto: null };
  }

  /**
   * Mostra a cena de erro. `opcoes`: titulo, mensagem, status, aoTentar
   * (funcao; sem ela o botao recarrega a pagina) e semBotao.
   */
  function erro(el, opcoes) {
    if (!el) { return; }
    garantirCss();
    parar(el);
    opcoes = opcoes || {};
    var c = classificar(opcoes);
    var mensagem = opcoes.mensagem || c.texto || '';
    el.classList.remove('hidden');
    el.removeAttribute('hidden');
    el.innerHTML = '<div class="ev ev-erro" role="alert">' + arteErro(c.selo) +
      '<p class="ev-titulo">' + esc(opcoes.titulo || c.titulo) + '</p>' +
      (mensagem ? '<p class="ev-texto">' + esc(mensagem) + '</p>' : '') +
      (opcoes.semBotao ? '' : '<div class="ev-acoes"><button type="button" class="ev-botao" data-ev="tentar">Tentar de novo</button></div>') +
      '</div>';
    var b = el.querySelector('[data-ev="tentar"]');
    if (b) {
      b.addEventListener('click', function () {
        if (typeof opcoes.aoTentar === 'function') { opcoes.aoTentar(); } else { global.location.reload(); }
      });
    }
  }

  function limpar(el) { if (el) { parar(el); el.innerHTML = ''; } }

  // ---- Ajuste automatico das paginas existentes ----
  function promoverCarregando(el) {
    if (el.querySelector('.ev')) { return; }
    var texto = (el.textContent || '').trim().replace(/\.{3}$|…$/, '');
    carregando(el, texto);
    // a cena ocupa o lugar do texto simples; o espacamento antigo sai
    el.classList.remove('py-20', 'py-16', 'p-6');
  }

  var ALVOS_ERRO = ['erroPagina', 'mensagemErro', 'listaErro'];

  function visivel(el) { return !el.classList.contains('hidden') && !el.hidden; }

  function promoverErro(el) {
    if (el.querySelector('.ev') || !visivel(el)) { return; }
    var texto = (el.textContent || '').trim();
    if (!texto) { return; }
    // a caixa vermelha antiga vira so um contentor da cena
    el.className = '';
    var status = /não encontrad/i.test(texto) ? 404 :
                 /Failed to fetch|NetworkError|Load failed|sem conexão/i.test(texto) ? 0 : undefined;
    var limpo = status === 0 ? '' : texto;
    erro(el, { mensagem: limpo, status: status });
  }

  function varrer() {
    document.querySelectorAll('#carregando, [data-ev-carregando]').forEach(promoverCarregando);
    ALVOS_ERRO.forEach(function (id) {
      var el = document.getElementById(id);
      if (el) { promoverErro(el); }
    });
  }

  function observar() {
    varrer();
    // as paginas mostram o erro trocando texto/classe: observa so esses elementos
    var obs = new MutationObserver(varrer);
    ALVOS_ERRO.forEach(function (id) {
      var el = document.getElementById(id);
      if (el) { obs.observe(el, { attributes: true, attributeFilter: ['class', 'hidden'], childList: true, characterData: true }); }
    });
  }

  garantirCss();
  if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', observar); } else { observar(); }

  global.EstadoVisual = { carregando: carregando, erro: erro, limpar: limpar };
})(window);
