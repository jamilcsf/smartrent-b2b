/**
 * Reportar problema (ADR-011): o formulario de relato de bug e o gesto de SACUDIR o celular que o abre.
 *
 * Tres formas de chegar ao formulario:
 *   1. Sacudir o aparelho (celular/tablet) - detector de aceleracao abaixo.
 *   2. O link "Reportar problema" no rodape (ou um botao discreto nas paginas sem rodape) - serve para o computador,
 *      para quem desligou o gesto e para quem nao tem sensor de movimento.
 *   3. window.ReportarBug.abrir() - para outras partes do front.
 *
 * Privacidade: o relato leva o caminho da pagina (sem query nem fragmento), a classe do aparelho, o tamanho da tela,
 * o texto que a pessoa escreveu e, se ela deixar, uma CAPTURA DA TELA (so a parte visivel, ate 720 px de largura,
 * JPEG). A captura e feita no navegador (html2canvas, servido por este site, carregado so quando o formulario abre),
 * ANTES de o formulario aparecer; campos de texto saem cobertos; nao ha captura nas paginas com dados pessoais ou
 * conversas (SEM_CAPTURA); a pessoa ve a previa e pode desmarcar. O servidor acrescenta o user-agent truncado. Nada
 * de IP nem cookies. Se a pessoa estiver logada, o relato fica ligado a conta (o formulario avisa).
 *
 * iOS (Safari) so libera o sensor de movimento depois de um toque da pessoa (DeviceMotionEvent.requestPermission),
 * por isso la aparece um aviso unico "Ativar sacudir". No Android o sensor ja vem liberado.
 *
 * Nao depende de ui.js, api.js nem do Tailwind: carrega o proprio CSS e funciona em qualquer pagina. Nao roda em
 * iframe (o mapa de calor do admin mostra o site dentro de um).
 */
(function (global) {
  'use strict';

  var doc = global.document;
  if (global.top !== global.self) { return; }

  var ENDPOINT = '/api/bugs';
  var CHAVE_GESTO = 'smartrent.shake'; // 'on' | 'off' (ausente = ainda nao decidiu)
  var MIN = 10;
  var VENDOR_CAPTURA = '/js/vendor/html2canvas.min.js';
  // Paginas com dados pessoais ou conversas: nunca se captura a tela nelas.
  var SEM_CAPTURA = /^\/(smartchat|login|cadastro|perfil|comunicados|verificar-email|confirmar-email|cancelar-exclusao)\.html$/;
  var CAPTURA_LARGURA = 720;
  var CAPTURA_MAX_CHARS = 600000; // o servidor aceita 500 KB de imagem; o corpo JSON tem teto de 1 MB
  var MAX = 1000;
  var CATEGORIAS = [
    { id: 'VISUAL', rotulo: 'Visual', dica: 'Algo fora do lugar' },
    { id: 'FUNCIONAL', rotulo: 'Não funciona', dica: 'Um botão ou fluxo falhou' },
    { id: 'DESEMPENHO', rotulo: 'Lento ou travando', dica: 'Demora para responder' },
    { id: 'OUTRO', rotulo: 'Outro', dica: 'Não sei classificar' }
  ];

  // ------------------------------------------------------------------ detector de sacudida

  /**
   * Tira a gravidade da leitura (filtro passa-baixa lento: o que ele segue e a gravidade e a inclinacao do aparelho)
   * e fica com o impulso da mao. Conta "picos" quando esse impulso passa de LIMITE m/s2 e dispara quando ha PICOS deles
   * dentro de JANELA ms. Andar com o celular gera impulsos de ~3 a 6 m/s2; sacudir passa de 15. A pausa evita abrir duas
   * vezes seguidas. Separado do DOM para poder ser testado com leituras falsas.
   */
  function criarDetector(opcoes) {
    var o = Object.assign({ limite: 11, picos: 4, janela: 1300, espacamento: 90, pausa: 4000, tau: 150 }, opcoes || {});
    var g = null; // gravidade estimada
    var tAnterior = 0;
    var acima = false;
    var tempos = [];
    var ultimoPico = -Infinity;
    var ultimaSacudida = -Infinity;
    return {
      /** Uma leitura do acelerometro (m/s2, com gravidade). Devolve true quando completou uma sacudida. */
      processar: function (x, y, z, agora) {
        if (x == null || y == null || z == null) { return false; }
        if (!g) { g = { x: x, y: y, z: z }; tAnterior = agora; return false; }
        var dt = Math.max(1, agora - tAnterior);
        tAnterior = agora;
        var k = o.tau / (o.tau + dt);
        g.x = k * g.x + (1 - k) * x;
        g.y = k * g.y + (1 - k) * y;
        g.z = k * g.z + (1 - k) * z;
        var hx = x - g.x, hy = y - g.y, hz = z - g.z;
        var impulso = Math.sqrt(hx * hx + hy * hy + hz * hz);
        var disparou = false;
        if (impulso > o.limite) {
          if (!acima && agora - ultimoPico >= o.espacamento) { // borda de subida = um pico
            ultimoPico = agora;
            tempos.push(agora);
            tempos = tempos.filter(function (t) { return agora - t <= o.janela; });
            if (tempos.length >= o.picos && agora - ultimaSacudida >= o.pausa) {
              ultimaSacudida = agora;
              tempos = [];
              disparou = true;
            }
          }
          acima = true;
        } else {
          acima = false;
        }
        return disparou;
      }
    };
  }

  // ------------------------------------------------------------------ preferencia do gesto

  function lerPref() { try { return global.localStorage.getItem(CHAVE_GESTO); } catch (e) { return null; } }
  function gravarPref(v) { try { global.localStorage.setItem(CHAVE_GESTO, v); } catch (e) { /* sem persistencia */ } }

  var temSensor = typeof global.DeviceMotionEvent !== 'undefined';
  var ehToque = !!(global.matchMedia && global.matchMedia('(pointer: coarse)').matches);
  var precisaPermissao = temSensor && typeof global.DeviceMotionEvent.requestPermission === 'function';
  var detector = criarDetector();
  var ouvindo = false;
  var aberto = false;

  function aoMover(e) {
    var a = e.accelerationIncludingGravity;
    if (!a || doc.visibilityState !== 'visible' || aberto) { return; }
    if (lerPref() === 'off') { return; }
    if (detector.processar(a.x, a.y, a.z, Date.now())) { abrir('SHAKE'); }
  }

  function comecarAOuvir() {
    if (ouvindo || !temSensor) { return; }
    ouvindo = true;
    global.addEventListener('devicemotion', aoMover);
  }

  /** Pede ao iOS a permissao do sensor. So funciona dentro de um toque. Resolve true se liberou. */
  function pedirPermissao() {
    if (!precisaPermissao) { comecarAOuvir(); return Promise.resolve(true); }
    return global.DeviceMotionEvent.requestPermission().then(function (r) {
      if (r === 'granted') { comecarAOuvir(); return true; }
      return false;
    }).catch(function () { return false; });
  }

  // ------------------------------------------------------------------ estilo

  var CSS = [
    // z-index acima do botao de acessibilidade do site (99990): um modal cobre tudo; senao o botao fica por cima da caixa de anexar a captura.
    '.srb-fundo{position:fixed;inset:0;z-index:100001;background:rgba(15,23,42,.62);display:flex;align-items:center;justify-content:center;padding:1rem;font-family:inherit;-webkit-tap-highlight-color:transparent}',
    '.srb-cartao{background:#fff;color:#334155;border-radius:1.25rem;box-shadow:0 25px 60px -12px rgba(15,23,42,.45);width:100%;max-width:30rem;max-height:92vh;max-height:92dvh;display:flex;flex-direction:column;overflow:hidden;animation:srb-entra .22s ease-out}',
    '.srb-topo{position:relative;background:linear-gradient(135deg,#0f172a 0%,#1e3a8a 60%,#2563eb 100%);color:#fff;padding:1rem 1.25rem 1rem 1.25rem;display:flex;align-items:center;gap:.9rem}',
    '.srb-topo svg{flex:none;width:4.6rem;height:4.6rem}',
    '.srb-topo h2{margin:0;font-size:1.125rem;line-height:1.25;font-weight:800;letter-spacing:-.01em}',
    '.srb-topo p{margin:.2rem 0 0;font-size:.8125rem;line-height:1.35;color:#bfdbfe}',
    '.srb-fechar{position:absolute;top:.5rem;right:.5rem;width:2.25rem;height:2.25rem;border:0;border-radius:9999px;background:rgba(255,255,255,.12);color:#fff;font-size:1.25rem;line-height:1;cursor:pointer}',
    '.srb-fechar:hover{background:rgba(255,255,255,.22)}',
    '.srb-corpo{padding:1rem 1.25rem;overflow-y:auto;-webkit-overflow-scrolling:touch}',
    '.srb-rotulo{display:block;font-size:.75rem;font-weight:700;color:#475569;margin:0 0 .4rem}',
    '.srb-chips{display:grid;grid-template-columns:1fr 1fr;gap:.5rem;margin:0 0 1rem;padding:0;border:0}',
    '.srb-chip{position:relative}',
    '.srb-chip input{position:absolute;opacity:0;inset:0;width:100%;height:100%;margin:0;cursor:pointer}',
    '.srb-chip span{display:block;border:1.5px solid #cbd5e1;border-radius:.75rem;padding:.55rem .7rem;background:#fff;transition:border-color .12s,background .12s}',
    '.srb-chip b{display:block;font-size:.8125rem;color:#0f172a}',
    '.srb-chip small{display:block;font-size:.6875rem;color:#64748b;margin-top:.1rem}',
    '.srb-chip input:checked+span{border-color:#2563eb;background:#eff6ff;box-shadow:0 0 0 3px rgba(37,99,235,.15)}',
    '.srb-chip input:focus-visible+span{outline:2px solid #1d4ed8;outline-offset:2px}',
    '.srb-texto{width:100%;box-sizing:border-box;border:1.5px solid #cbd5e1;border-radius:.75rem;padding:.65rem .75rem;font:inherit;font-size:16px;color:#0f172a;resize:vertical;min-height:6.5rem;background:#fff}',
    '.srb-texto:focus{outline:none;border-color:#2563eb;box-shadow:0 0 0 3px rgba(37,99,235,.18)}',
    '.srb-contagem{display:flex;justify-content:space-between;gap:.5rem;font-size:.6875rem;color:#64748b;margin:.3rem 0 .9rem}',
    '.srb-contagem .srb-erro{color:#be123c;font-weight:700}',
    '.srb-junto{background:#f8fafc;border:1px solid #e2e8f0;border-radius:.75rem;padding:.65rem .8rem;font-size:.75rem;line-height:1.45;color:#475569}',
    '.srb-junto b{color:#0f172a}',
    '.srb-junto ul{margin:.25rem 0 0;padding-left:1.1rem;list-style:disc}',
    '.srb-captura{margin:0 0 .9rem}',
    '.srb-anexa{display:flex;align-items:flex-start;gap:.5rem;font-size:.75rem;color:#475569;cursor:pointer;line-height:1.4}',
    '.srb-anexa input{margin-top:.15rem;accent-color:#2563eb;width:1rem;height:1rem;flex:none}',
    '.srb-anexa b{color:#0f172a}',
    '.srb-miniatura{display:block;width:100%;max-height:11rem;object-fit:contain;object-position:top;border:1px solid #e2e8f0;border-radius:.75rem;margin-top:.5rem;background:#f1f5f9;transition:opacity .15s}',
    '.srb-miniatura.srb-fora{opacity:.35}',
    '.srb-nota{font-size:.75rem;line-height:1.4;color:#64748b;background:#f8fafc;border:1px dashed #cbd5e1;border-radius:.75rem;padding:.55rem .75rem;margin:0 0 .9rem}',
    '.srb-capturando{position:fixed;z-index:100001;left:50%;bottom:max(1rem,env(safe-area-inset-bottom));transform:translateX(-50%);background:#0f172a;color:#fff;border-radius:9999px;padding:.55rem 1rem;font-size:.8125rem;font-weight:700;box-shadow:0 10px 25px rgba(15,23,42,.35)}',
    '.srb-gesto{display:flex;align-items:flex-start;gap:.5rem;margin-top:.8rem;font-size:.75rem;color:#475569;cursor:pointer}',
    '.srb-gesto input{margin-top:.15rem;accent-color:#2563eb;width:1rem;height:1rem}',
    '.srb-rodape{display:flex;justify-content:flex-end;gap:.5rem;padding:.8rem 1.25rem;border-top:1px solid #f1f5f9;padding-bottom:max(.8rem,env(safe-area-inset-bottom))}',
    '.srb-btn{border-radius:.75rem;padding:.6rem 1rem;font:inherit;font-size:.8125rem;font-weight:700;cursor:pointer;border:1px solid #cbd5e1;background:#fff;color:#334155}',
    '.srb-btn:hover{background:#f8fafc}',
    '.srb-btn.srb-primario{background:#2563eb;border-color:#2563eb;color:#fff}',
    '.srb-btn.srb-primario:hover{background:#1d4ed8}',
    '.srb-btn:disabled{opacity:.45;cursor:not-allowed}',
    '.srb-falha{margin:0 0 .8rem;padding:.6rem .75rem;border-radius:.75rem;background:#fff1f2;border:1px solid #fecdd3;color:#9f1239;font-size:.8125rem;font-weight:600}',
    '.srb-ok{padding:1.6rem 1.25rem 1.2rem;text-align:center}',
    // O Tailwind faz todo svg virar bloco; sem margin auto a ilustracao fica na esquerda enquanto o texto fica centralizado.
    '.srb-ok svg{display:block;margin:0 auto;width:6rem;height:6rem}',
    '.srb-ok h3{margin:.4rem 0 .2rem;font-size:1.125rem;color:#0f172a;font-weight:800}',
    '.srb-ok p{margin:.2rem 0;font-size:.875rem;color:#475569;line-height:1.45}',
    '.srb-ok .srb-codigo{display:inline-block;margin-top:.5rem;padding:.2rem .6rem;border-radius:9999px;background:#eff6ff;color:#1d4ed8;font-weight:800;font-size:.8125rem}',
    '.srb-aviso{position:fixed;z-index:85;left:max(.75rem,env(safe-area-inset-left));right:max(.75rem,env(safe-area-inset-right));bottom:max(.75rem,env(safe-area-inset-bottom));max-width:26rem;margin:0 auto;background:#0f172a;color:#fff;border-radius:1rem;padding:.8rem .9rem;display:flex;gap:.7rem;align-items:center;box-shadow:0 12px 30px rgba(15,23,42,.35);font-size:.8125rem;line-height:1.35}',
    '.srb-aviso svg{flex:none;width:2.2rem;height:2.2rem}',
    '.srb-aviso div{flex:1}',
    '.srb-aviso button{border:0;border-radius:.6rem;padding:.45rem .75rem;font:inherit;font-weight:800;font-size:.75rem;cursor:pointer}',
    '.srb-aviso .srb-sim{background:#2563eb;color:#fff}',
    '.srb-aviso .srb-nao{background:transparent;color:#cbd5e1}',
    '.srb-link{background:none;border:0;padding:0;margin:.35rem 0 0;font:inherit;font-size:.75rem;font-weight:700;color:#2563eb;text-decoration:underline;cursor:pointer}',
    '.srb-flutuante{position:fixed;z-index:60;left:max(.75rem,env(safe-area-inset-left));bottom:max(.75rem,env(safe-area-inset-bottom));width:2.5rem;height:2.5rem;border-radius:9999px;border:1px solid #cbd5e1;background:#fff;color:#475569;box-shadow:0 4px 14px rgba(15,23,42,.15);cursor:pointer;display:flex;align-items:center;justify-content:center;opacity:.78}',
    '.srb-flutuante:hover,.srb-flutuante:focus-visible{opacity:1;color:#2563eb}',
    '.srb-flutuante svg{width:1.2rem;height:1.2rem}',
    '@keyframes srb-entra{from{opacity:0;transform:translateY(14px) scale(.98)}to{opacity:1;transform:none}}',
    '@keyframes srb-treme{0%,100%{transform:rotate(0)}20%{transform:rotate(-9deg)}40%{transform:rotate(8deg)}60%{transform:rotate(-6deg)}80%{transform:rotate(4deg)}}',
    '.srb-treme{transform-origin:50% 60%;animation:srb-treme 1.1s ease-in-out infinite}',
    // Celular: folha encostada nas laterais e no fundo, so com os cantos de cima arredondados. O mobile.css poe 1rem de padding
    // em todo [role=dialog][aria-modal] e limita o filho a 90% da altura; o !important desfaz isso so aqui (a area segura do
    // aparelho fica por conta do padding do rodape da folha).
    '@media (max-width:639px){.srb-fundo{align-items:flex-end;padding:0!important}.srb-fundo>.srb-cartao{width:100%;max-width:none;border-radius:1.25rem 1.25rem 0 0;max-height:92vh!important;max-height:92dvh!important}}',
    '@media (prefers-reduced-motion:reduce){.srb-cartao{animation:none}.srb-treme{animation:none}}'
  ].join('\n');

  function injetarCss() {
    if (doc.getElementById('srb-css')) { return; }
    var s = doc.createElement('style');
    s.id = 'srb-css';
    s.textContent = CSS;
    (doc.head || doc.documentElement).appendChild(s);
  }

  // ------------------------------------------------------------------ ilustracoes (SVG do tema: azul SmartRent)

  /** Celular tremendo com arcos de movimento e um inseto (o "bug"). */
  var ARTE_CELULAR =
    '<svg viewBox="0 0 96 96" aria-hidden="true" focusable="false">' +
    '<path d="M14 36c-5 7-5 17 0 24M8 30c-8 11-8 25 0 36M82 36c5 7 5 17 0 24M88 30c8 11 8 25 0 36" fill="none" stroke="#93c5fd" stroke-width="3" stroke-linecap="round" opacity=".85"/>' +
    '<g class="srb-treme">' +
    '<rect x="29" y="12" width="38" height="72" rx="8" fill="#0b1226" stroke="#dbeafe" stroke-width="3"/>' +
    '<rect x="34" y="20" width="28" height="50" rx="3" fill="#2563eb"/>' +
    '<rect x="41" y="15" width="14" height="2.5" rx="1.2" fill="#475569"/>' +
    '<circle cx="48" cy="77" r="3" fill="none" stroke="#94a3b8" stroke-width="1.6"/>' +
    '<ellipse cx="48" cy="48" rx="7.5" ry="9" fill="#fb7185"/>' +
    '<path d="M48 39v18" stroke="#0f172a" stroke-width="1.6"/>' +
    '<circle cx="45" cy="45" r="1.5" fill="#0f172a"/><circle cx="51" cy="51" r="1.5" fill="#0f172a"/><circle cx="51.5" cy="44" r="1.2" fill="#0f172a"/>' +
    '<circle cx="48" cy="37.5" r="3.2" fill="#0f172a"/>' +
    '<path d="M46 35.5l-3-3.5M50 35.5l3-3.5M40.8 44l-4-1.5M55.2 44l4-1.5M40.8 52l-4 2M55.2 52l4 2" stroke="#0f172a" stroke-width="1.4" stroke-linecap="round"/>' +
    '</g></svg>';

  var ARTE_OK =
    '<svg viewBox="0 0 96 96" aria-hidden="true" focusable="false">' +
    '<circle cx="48" cy="48" r="40" fill="#dbeafe"/><circle cx="48" cy="48" r="30" fill="#2563eb"/>' +
    '<path d="M35 49l9 9 18-20" fill="none" stroke="#fff" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>' +
    '<path d="M12 22l5 5M84 20l-5 5M14 76l5-4M82 78l-5-4" stroke="#93c5fd" stroke-width="3" stroke-linecap="round"/>' +
    '<circle cx="80" cy="46" r="3" fill="#fb7185"/><circle cx="16" cy="48" r="2.5" fill="#fbbf24"/></svg>';

  var ICONE_BUG =
    '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">' +
    '<path d="M8 2l1.9 1.9M16 2l-1.9 1.9M9 7.1V6a3 3 0 0 1 6 0v1.1"/><path d="M12 20a6 6 0 0 1-6-6v-3a4 4 0 0 1 4-4h4a4 4 0 0 1 4 4v3a6 6 0 0 1-6 6z"/>' +
    '<path d="M12 20v-9M6.5 13H2M3 21c0-2.1 1.7-3.9 3.8-4M20.97 21c0-2.1-1.7-3.9-3.8-4M22 13h-4.5M3 5a4 4 0 0 0 3.2 3.9M21 5a4 4 0 0 1-3.2 3.9"/></svg>';

  // ------------------------------------------------------------------ contexto e envio

  function token() {
    try { if (global.Auth && global.Auth.getToken) { return global.Auth.getToken(); } } catch (e) { /* segue */ }
    try { return global.localStorage.getItem('smartrent.token'); } catch (e) { return null; }
  }

  function usuario() {
    try { return global.Auth && global.Auth.getUser ? global.Auth.getUser() : null; } catch (e) { return null; }
  }

  function descreverAparelho() {
    var l = global.innerWidth;
    var classe = l < 768 ? 'celular' : (l < 1024 ? 'tablet' : 'computador');
    return classe + ' (' + l + '×' + global.innerHeight + ')';
  }

  function enviarRelato(dados) {
    function pedir(comToken) {
      var cab = { 'Content-Type': 'application/json' };
      var t = comToken ? token() : null;
      if (t) { cab.Authorization = 'Bearer ' + t; }
      return global.fetch(ENDPOINT, { method: 'POST', headers: cab, body: JSON.stringify(dados) });
    }
    // Um token vencido nao pode impedir o relato: se o servidor recusar a sessao, tenta de novo como visitante.
    return pedir(true).then(function (r) { return r.status === 401 ? pedir(false) : r; }).then(function (r) {
      return r.json().catch(function () { return null; }).then(function (corpo) {
        if (!r.ok) {
          var e = new Error((corpo && corpo.erro) || 'Não foi possível enviar agora. Tente novamente.');
          e.status = r.status;
          throw e;
        }
        return corpo;
      });
    });
  }

  // ------------------------------------------------------------------ captura da tela

  function carregarBiblioteca() {
    return new Promise(function (resolve, reject) {
      if (global.html2canvas) { resolve(global.html2canvas); return; }
      var s = doc.createElement('script');
      s.src = VENDOR_CAPTURA;
      s.onload = function () { global.html2canvas ? resolve(global.html2canvas) : reject(new Error('sem biblioteca')); };
      s.onerror = function () { reject(new Error('nao carregou')); };
      (doc.head || doc.documentElement).appendChild(s);
    });
  }

  /** Fora da imagem: o proprio formulario, avisos do relato, toasts e o que a pagina marcar com data-srb-ignorar. */
  function ignorarNaCaptura(e) {
    return !!(e.classList && (e.classList.contains('srb-fundo') || e.classList.contains('srb-aviso') ||
      e.classList.contains('srb-capturando') || e.classList.contains('srb-flutuante') || e.id === 'toasts' ||
      (e.hasAttribute && e.hasAttribute('data-srb-ignorar'))));
  }

  /** No clone (nunca na pagina de verdade): cobre o que a pessoa digitou em campos de texto. */
  function cobrirCampos(clone) {
    var livres = { checkbox: 1, radio: 1, range: 1, button: 1, submit: 1, reset: 1, hidden: 1, file: 1, color: 1, image: 1 };
    clone.querySelectorAll('input, textarea').forEach(function (c) {
      var tipo = (c.type || '').toLowerCase();
      if (livres[tipo] || !c.value) { return; }
      c.value = '\u2022\u2022\u2022\u2022\u2022\u2022';
    });
  }

  /**
   * Foto da parte visivel da pagina, antes de o formulario aparecer. Sempre resolve: {dataUrl, largura, altura} ou
   * {motivo} ('pagina-sensivel' | 'demorou' | 'falhou' | 'grande'). A captura e opcional e nunca impede o relato.
   */
  function capturarTela() {
    if (SEM_CAPTURA.test(global.location.pathname)) { return Promise.resolve({ motivo: 'pagina-sensivel' }); }
    var limite = new Promise(function (resolve) { global.setTimeout(function () { resolve({ motivo: 'demorou' }); }, 6000); });
    var feita = carregarBiblioteca().then(function (h2c) {
      var escala = Math.min(1, CAPTURA_LARGURA / Math.max(1, global.innerWidth));
      return h2c(doc.documentElement, {
        x: global.scrollX, y: global.scrollY, width: global.innerWidth, height: global.innerHeight,
        windowWidth: global.innerWidth, windowHeight: global.innerHeight, scale: escala, useCORS: true,
        logging: false, backgroundColor: '#ffffff', ignoreElements: ignorarNaCaptura,
        onclone: function (d) { cobrirCampos(d); }
      });
    }).then(function (canvas) {
      var url = canvas.toDataURL('image/jpeg', 0.6);
      if (url.length > CAPTURA_MAX_CHARS) { url = canvas.toDataURL('image/jpeg', 0.35); }
      if (url.length > CAPTURA_MAX_CHARS) { return { motivo: 'grande' }; }
      return { dataUrl: url, largura: canvas.width, altura: canvas.height };
    }).catch(function () { return { motivo: 'falhou' }; });
    return Promise.race([feita, limite]);
  }

  // ------------------------------------------------------------------ formulario

  var rascunho = { texto: '', categoria: null };
  var fundoAtual = null;
  var focoAnterior = null;

  function el(tag, classe, html) {
    var n = doc.createElement(tag);
    if (classe) { n.className = classe; }
    if (html != null) { n.innerHTML = html; }
    return n;
  }

  function abrir(origem) {
    if (aberto) { return; }
    aberto = true;
    origem = origem === 'SHAKE' ? 'SHAKE' : 'MENU';
    injetarCss();
    focoAnterior = doc.activeElement;
    if (origem === 'SHAKE' && global.navigator.vibrate) { try { global.navigator.vibrate(40); } catch (e) { /* sem vibracao */ } }

    // A foto e tirada ANTES de o formulario existir; enquanto isso, um aviso pequeno (fora da imagem).
    var aviso = el('div', 'srb-capturando', 'Capturando a tela…');
    aviso.setAttribute('role', 'status');
    doc.body.appendChild(aviso);
    capturarTela().then(function (captura) {
      if (aviso.parentNode) { aviso.parentNode.removeChild(aviso); }
      mostrarFormulario(origem, captura);
    });
  }

  function mostrarFormulario(origem, captura) {
    var u = usuario();
    var pagina = global.location.pathname;
    var fundo = el('div', 'srb-fundo');
    fundo.setAttribute('role', 'dialog');
    fundo.setAttribute('aria-modal', 'true');
    fundo.setAttribute('aria-labelledby', 'srbTitulo');
    fundoAtual = fundo;

    var chips = CATEGORIAS.map(function (c) {
      return '<label class="srb-chip"><input type="radio" name="srbCategoria" value="' + c.id + '"' +
        (rascunho.categoria === c.id ? ' checked' : '') + '><span><b>' + c.rotulo + '</b><small>' + c.dica + '</small></span></label>';
    }).join('');

    fundo.innerHTML =
      '<div class="srb-cartao" tabindex="-1" id="srbCartao">' +
        '<div class="srb-topo">' + ARTE_CELULAR +
          '<div><h2 id="srbTitulo">Algo deu errado?</h2>' +
          '<p>' + (origem === 'SHAKE' ? 'Você sacudiu o celular, então abrimos o relato de problema.' : 'Conte o que aconteceu. Leva menos de um minuto.') + '</p></div>' +
          '<button type="button" class="srb-fechar" id="srbFechar" aria-label="Fechar">×</button></div>' +
        '<form class="srb-corpo" id="srbForm" novalidate>' +
          '<p class="srb-falha" id="srbFalha" role="alert" hidden></p>' +
          '<fieldset class="srb-chips"><legend class="srb-rotulo">O que aconteceu?</legend>' + chips + '</fieldset>' +
          '<label class="srb-rotulo" for="srbTexto">Conte com suas palavras</label>' +
          '<textarea class="srb-texto" id="srbTexto" maxlength="' + MAX + '" placeholder="Ex.: ao tocar em Reservar, a tela fica branca e nada acontece."></textarea>' +
          '<div class="srb-contagem"><span id="srbDica">Quanto mais detalhes, mais rápido corrigimos.</span><span id="srbConta">0/' + MAX + '</span></div>' +
          '<div class="srb-captura" id="srbCaptura"></div>' +
          '<div class="srb-junto"><b>O que vai junto com o relato</b><ul>' +
            '<li>A página em que você está: <b id="srbPagina"></b></li>' +
            '<li>O aparelho e o tamanho da tela: <b id="srbAparelho"></b></li>' +
            '<li id="srbQuem"></li></ul>' +
            '<div style="margin-top:.3rem">Não enviamos senhas nem o que você digitou: os campos de texto saem cobertos na captura.</div></div>' +
          (temSensor && ehToque ? '<label class="srb-gesto"><input type="checkbox" id="srbGesto"><span>Abrir este formulário quando eu sacudir o celular</span></label>' : '') +
        '</form>' +
        '<div class="srb-rodape"><button type="button" class="srb-btn" id="srbCancelar">Cancelar</button>' +
          '<button type="submit" form="srbForm" class="srb-btn srb-primario" id="srbEnviar">Enviar relato</button></div>' +
      '</div>';
    doc.body.appendChild(fundo);

    // Texto dinamico sempre por textContent (nunca HTML).
    fundo.querySelector('#srbPagina').textContent = pagina;
    fundo.querySelector('#srbAparelho').textContent = descreverAparelho();
    fundo.querySelector('#srbQuem').textContent = u && u.nome
      ? 'Quem enviou: ' + u.nome + ' (você está logado, o relato fica ligado à sua conta).'
      : 'Quem enviou: ninguém. O envio é anônimo porque você não está logado.';

    var areaCaptura = fundo.querySelector('#srbCaptura');
    var anexar = null;
    if (captura && captura.dataUrl) {
      areaCaptura.innerHTML = '<label class="srb-anexa"><input type="checkbox" id="srbAnexar" checked><span><b>Anexar a captura da tela</b><br>' +
        'É uma imagem do que você via antes de abrir este formulário. Os campos de texto saem cobertos e só a administração vê.</span></label>' +
        '<img class="srb-miniatura" id="srbMiniatura" alt="Prévia da captura de tela que será enviada">';
      areaCaptura.querySelector('#srbMiniatura').src = captura.dataUrl;
      anexar = areaCaptura.querySelector('#srbAnexar');
      anexar.addEventListener('change', function () {
        areaCaptura.querySelector('#srbMiniatura').classList.toggle('srb-fora', !anexar.checked);
      });
    } else {
      areaCaptura.className = 'srb-nota';
      areaCaptura.textContent = captura && captura.motivo === 'pagina-sensivel'
        ? 'Nesta página (dados pessoais ou conversas) não anexamos captura de tela.'
        : 'Não foi possível capturar a tela agora. O relato vai só com o texto.';
    }

    var texto = fundo.querySelector('#srbTexto');
    var conta = fundo.querySelector('#srbConta');
    var falha = fundo.querySelector('#srbFalha');
    var enviar = fundo.querySelector('#srbEnviar');
    texto.value = rascunho.texto;

    function atualizar() {
      var n = texto.value.trim().length;
      conta.textContent = texto.value.length + '/' + MAX;
      conta.className = n > 0 && n < MIN ? 'srb-erro' : '';
      rascunho.texto = texto.value;
    }
    function mostrarFalha(msg) { falha.textContent = msg; falha.hidden = !msg; }
    texto.addEventListener('input', function () { atualizar(); mostrarFalha(''); });
    atualizar();
    fundo.querySelectorAll('input[name="srbCategoria"]').forEach(function (r) {
      r.addEventListener('change', function () { rascunho.categoria = r.value; mostrarFalha(''); });
    });

    var gesto = fundo.querySelector('#srbGesto');
    if (gesto) {
      gesto.checked = lerPref() !== 'off';
      gesto.addEventListener('change', function () {
        gravarPref(gesto.checked ? 'on' : 'off');
        if (gesto.checked) { pedirPermissao(); }
      });
    }

    function fechar() {
      aberto = false;
      doc.removeEventListener('keydown', aoTecla);
      if (fundo.parentNode) { fundo.parentNode.removeChild(fundo); }
      fundoAtual = null;
      try { if (focoAnterior && focoAnterior.focus) { focoAnterior.focus(); } } catch (e) { /* elemento sumiu */ }
    }
    function aoTecla(e) {
      if (e.key === 'Escape') { fechar(); return; }
      if (e.key === 'Tab') { // mantem o foco dentro do formulario
        var itens = fundo.querySelectorAll('button:not([disabled]),input,textarea');
        if (!itens.length) { return; }
        var primeiro = itens[0], ultimo = itens[itens.length - 1];
        if (e.shiftKey && doc.activeElement === primeiro) { e.preventDefault(); ultimo.focus(); }
        else if (!e.shiftKey && doc.activeElement === ultimo) { e.preventDefault(); primeiro.focus(); }
      }
    }
    doc.addEventListener('keydown', aoTecla);
    fundo.addEventListener('click', function (e) { if (e.target === fundo) { fechar(); } });
    fundo.querySelector('#srbFechar').addEventListener('click', fechar);
    fundo.querySelector('#srbCancelar').addEventListener('click', fechar);

    fundo.querySelector('#srbForm').addEventListener('submit', function (e) {
      e.preventDefault();
      mostrarFalha('');
      var marcada = fundo.querySelector('input[name="srbCategoria"]:checked');
      if (!marcada) { mostrarFalha('Escolha o tipo de problema.'); return; }
      if (texto.value.trim().length < MIN) {
        mostrarFalha('Descreva o problema com pelo menos ' + MIN + ' caracteres.');
        texto.focus();
        return;
      }
      enviar.disabled = true;
      enviar.textContent = 'Enviando…';
      enviarRelato({
        descricao: texto.value.trim(), categoria: marcada.value, origem: origem, pagina: pagina,
        largura: global.innerWidth, altura: global.innerHeight,
        captura: anexar && anexar.checked ? captura.dataUrl : null
      }).then(function (r) {
        rascunho = { texto: '', categoria: null };
        mostrarSucesso(fundo, r && r.id, fechar, !!(anexar && anexar.checked) && !(r && r.capturaAnexada));
      }).catch(function (err) {
        enviar.disabled = false;
        enviar.textContent = 'Enviar relato';
        mostrarFalha(err && err.message ? err.message : 'Não foi possível enviar agora. Tente novamente.');
      });
    });

    var cartao = fundo.querySelector('#srbCartao');
    (global.innerWidth >= 768 ? texto : cartao).focus({ preventScroll: true });
  }

  function mostrarSucesso(fundo, id, fechar, semCaptura) {
    var cartao = fundo.querySelector('#srbCartao');
    cartao.innerHTML =
      '<div class="srb-ok" role="status">' + ARTE_OK + '<h3>Recebemos seu relato</h3>' +
      '<p>Obrigado por avisar. A equipe vai olhar com atenção.</p>' +
      (semCaptura ? '<p>A captura da tela não pôde ser anexada, mas o seu relato foi enviado.</p>' : '') +
      (id ? '<span class="srb-codigo">Relato nº ' + Number(id) + '</span>' : '') + '</div>' +
      '<div class="srb-rodape"><button type="button" class="srb-btn srb-primario" id="srbOk">Fechar</button></div>';
    var ok = cartao.querySelector('#srbOk');
    ok.addEventListener('click', fechar);
    ok.focus();
  }

  // ------------------------------------------------------------------ pontos de entrada (rodape, aviso do iOS)

  function criarPontoDeEntrada() {
    if (doc.querySelector('[data-srb-entrada]')) { return; }
    injetarCss();
    var rodape = doc.querySelector('footer');
    if (rodape) {
      var b = el('button', 'srb-link', 'Reportar problema');
      b.type = 'button';
      b.setAttribute('data-srb-entrada', '1');
      b.id = 'srbLinkRodape';
      b.addEventListener('click', function () { abrir('MENU'); });
      var p = el('p', '');
      p.style.textAlign = 'center';
      p.style.margin = '0';
      p.appendChild(b);
      rodape.appendChild(p);
    } else {
      var f = el('button', 'srb-flutuante', ICONE_BUG);
      f.type = 'button';
      f.id = 'srbFlutuante';
      f.setAttribute('data-srb-entrada', '1');
      f.setAttribute('aria-label', 'Reportar problema');
      f.title = 'Reportar problema';
      f.addEventListener('click', function () { abrir('MENU'); });
      doc.body.appendChild(f);
    }
  }

  /** iOS: o sensor so e liberado por um toque. Mostra um convite unico, que a pessoa aceita ou dispensa para sempre. */
  function convidarAtivarNoIos() {
    if (lerPref() === 'off') { return; }
    if (lerPref() === 'on') {
      // Ja aceitou antes: o Safari volta a pedir a cada sessao, entao renova no primeiro toque da pagina.
      var renovar = function () { doc.removeEventListener('click', renovar, true); pedirPermissao(); };
      doc.addEventListener('click', renovar, true);
      return;
    }
    injetarCss();
    var c = el('div', 'srb-aviso',
      ARTE_CELULAR.replace('class="srb-treme"', '') +
      '<div><b>Achou um erro?</b><br>Ative para abrir o relato sacudindo o celular.</div>' +
      '<button type="button" class="srb-sim" id="srbAtivar">Ativar</button>' +
      '<button type="button" class="srb-nao" id="srbDepois" aria-label="Agora não">Agora não</button>');
    c.setAttribute('role', 'region');
    c.setAttribute('aria-label', 'Ativar relato de problema por sacudida');
    doc.body.appendChild(c);
    c.querySelector('#srbAtivar').addEventListener('click', function () {
      pedirPermissao().then(function (ok) {
        gravarPref(ok ? 'on' : 'off');
        if (c.parentNode) { c.parentNode.removeChild(c); }
      });
    });
    c.querySelector('#srbDepois').addEventListener('click', function () {
      gravarPref('off');
      if (c.parentNode) { c.parentNode.removeChild(c); }
    });
  }

  function iniciar() {
    criarPontoDeEntrada();
    if (!temSensor) { return; }
    if (precisaPermissao) {
      if (global.innerWidth < 1024) { convidarAtivarNoIos(); }
    } else {
      comecarAOuvir();
    }
  }

  global.ReportarBug = { abrir: abrir, _criarDetector: criarDetector };

  if (doc.readyState === 'loading') { doc.addEventListener('DOMContentLoaded', iniciar); } else { iniciar(); }
})(window);
