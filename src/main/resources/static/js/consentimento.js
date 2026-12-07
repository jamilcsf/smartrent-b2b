/**
 * Aceite de cookies e armazenamento no navegador (ADR-009).
 *
 * So as metricas anonimas de navegacao sao opcionais: o coletor (telemetria.js) pergunta aqui antes de registrar
 * ou enviar qualquer coisa. Login, seguranca e preferencias sao necessarios ao funcionamento. A escolha fica
 * apenas neste navegador; nao ha cookie proprio nem registro no servidor. "Do Not Track" e "Global Privacy
 * Control" valem como recusa. Nao roda dentro de iframe (o mapa de calor do admin).
 *
 * TODO(juridico) - PENDENTE DE REVISAO: os textos abaixo sao provisorios. Ao mudar o que e coletado ou o sentido
 * do texto, incremente VERSAO para perguntar de novo.
 */
(function (global) {
  'use strict';

  var CHAVE = 'smartrent.consentimento';
  var VERSAO = '1';
  var doc = global.document;
  var emIframe = global.top !== global.self;
  var memoria = null; // usada so quando o navegador nao deixa gravar
  var faixa = null;

  function sinalDoNavegador() {
    return global.navigator.doNotTrack === '1' || !!global.navigator.globalPrivacyControl;
  }

  function escolha() {
    if (memoria) { return memoria; }
    try {
      var salvo = JSON.parse(global.localStorage.getItem(CHAVE) || 'null');
      return salvo && salvo.versao === VERSAO ? salvo : null;
    } catch (e) {
      return null;
    }
  }

  function permiteMetricas() {
    if (emIframe || sinalDoNavegador()) { return false; }
    var e = escolha();
    return !!e && e.metricas === true;
  }

  function avisarMudanca() {
    doc.dispatchEvent(new CustomEvent('consentimento:mudou', { detail: { metricas: permiteMetricas() } }));
  }

  function definir(aceita) {
    var nova = { versao: VERSAO, metricas: aceita === true, quando: new Date().toISOString() };
    try {
      global.localStorage.setItem(CHAVE, JSON.stringify(nova));
      memoria = null;
    } catch (e) {
      memoria = nova; // vale so para esta pagina; a faixa volta na proxima
    }
    fechar();
    avisarMudanca();
  }

  // ---------------------------------------------------------------- faixa
  function alturaFaixa() {
    return faixa ? faixa.offsetHeight : 0;
  }

  /** Reserva espaco no fim da pagina para a faixa nao esconder conteudo nem o botao de acessibilidade. */
  function ajustarEspaco() {
    var altura = alturaFaixa();
    doc.body.style.paddingBottom = altura ? altura + 'px' : '';
    doc.dispatchEvent(new CustomEvent('consentimento:faixa'));
  }

  function textoDaSituacao() {
    if (sinalDoNavegador()) {
      return 'Seu navegador pede para não ser rastreado, então as métricas ficam desligadas.';
    }
    var e = escolha();
    if (!e) { return ''; }
    return e.metricas ? 'Escolha atual: métricas anônimas aceitas.' : 'Escolha atual: métricas anônimas recusadas.';
  }

  function montar() {
    var botoes = sinalDoNavegador()
      ? '<button type="button" class="cons-btn cons-escolha" data-cons="fechar">Fechar</button>'
      : '<button type="button" class="cons-btn cons-escolha" data-cons="recusar">Recusar</button>' +
        '<button type="button" class="cons-btn cons-escolha" data-cons="aceitar">Aceitar</button>';
    var el = doc.createElement('section');
    el.id = 'consFaixa';
    el.setAttribute('aria-labelledby', 'consTitulo');
    el.innerHTML =
      '<div class="cons-caixa">' +
      '<div class="cons-texto">' +
      '<h2 id="consTitulo">Cookies e privacidade</h2>' +
      '<p>Usamos o armazenamento do navegador para o login, a segurança e as suas preferências. ' +
      'Com a sua permissão, também medimos a navegação de forma anônima para melhorar o site.</p>' +
      '<p class="cons-situacao" role="status"></p>' +
      '<button type="button" class="cons-link" data-cons="detalhes" aria-expanded="false" aria-controls="consDetalhes">Saiba mais</button>' +
      '</div>' +
      '<div class="cons-acoes">' + botoes + '</div>' +
      '<div id="consDetalhes" class="cons-detalhes" hidden>' +
      '<h3>Necessários (sempre ativos)</h3>' +
      '<p>Manter você conectado e proteger o acesso. O login com Google e a verificação reCAPTCHA são serviços do ' +
      'Google, usados nas telas de acesso e de conta, e podem gravar cookies do próprio Google.</p>' +
      '<h3>Preferências (sempre ativas)</h3>' +
      '<p>Opções de acessibilidade, o último imóvel aberto no calendário e esta escolha, guardados neste navegador.</p>' +
      '<h3>Métricas anônimas (opcionais)</h3>' +
      '<p>Páginas abertas, posição dos cliques, rolagem e tempo na página, com um identificador sorteado que vale ' +
      'só para a aba. Sem o que você digita e sem identificar você. Respeitamos "Do Not Track" e ' +
      '"Global Privacy Control".</p>' +
      '<p>Você pode mudar a escolha em "Preferências de cookies", no fim da página. Detalhes na ' +
      '<a href="/cookies.html">Política de Cookies</a> e na <a href="/privacidade.html">Política de Privacidade</a>. Texto provisório, em revisão.</p>' +
      '</div>' +
      '</div>';
    el.querySelector('.cons-situacao').textContent = textoDaSituacao();
    el.addEventListener('click', aoClicar);
    return el;
  }

  function aoClicar(e) {
    var alvo = e.target.closest('[data-cons]');
    if (!alvo) { return; }
    var acao = alvo.getAttribute('data-cons');
    if (acao === 'aceitar') { definir(true); return; }
    if (acao === 'recusar') { definir(false); return; }
    if (acao === 'fechar') { fechar(); return; }
    var detalhes = faixa.querySelector('#consDetalhes');
    detalhes.hidden = !detalhes.hidden;
    alvo.setAttribute('aria-expanded', String(!detalhes.hidden));
    alvo.textContent = detalhes.hidden ? 'Saiba mais' : 'Mostrar menos';
    ajustarEspaco();
  }

  function mostrar() {
    if (faixa) { return; }
    faixa = montar();
    doc.body.appendChild(faixa);
    ajustarEspaco();
  }

  function fechar() {
    if (!faixa) { return; }
    faixa.remove();
    faixa = null;
    ajustarEspaco();
  }

  /** Reabre a faixa a pedido do usuario, com o foco no primeiro botao de escolha. */
  function abrir() {
    if (emIframe) { return; }
    mostrar();
    faixa.querySelector('.cons-escolha').focus();
  }

  function criarLink() {
    var botao = doc.createElement('button');
    botao.type = 'button';
    botao.className = 'cons-link cons-preferencias';
    botao.textContent = 'Preferências de cookies';
    botao.addEventListener('click', abrir);
    var rodape = doc.querySelector('footer');
    if (!rodape) {
      rodape = doc.createElement('div');
      rodape.className = 'cons-rodape';
      doc.body.appendChild(rodape);
    }
    var politicas = doc.createElement('nav');
    politicas.className = 'cons-politicas';
    politicas.setAttribute('aria-label', 'Políticas da plataforma');
    politicas.innerHTML = '<a href="/privacidade.html">Política de Privacidade</a>' +
      '<a href="/cookies.html">Política de Cookies</a><a href="/qualidade.html">Política de Qualidade</a>';
    politicas.appendChild(botao);
    rodape.appendChild(politicas);
  }

  function iniciar() {
    var css = doc.createElement('link');
    css.rel = 'stylesheet';
    css.href = '/css/consentimento.css';
    // A altura so e confiavel depois do estilo carregado.
    css.addEventListener('load', ajustarEspaco);
    doc.head.appendChild(css);
    criarLink();
    if (!escolha() && !sinalDoNavegador()) { mostrar(); }
    global.addEventListener('resize', function () { if (faixa) { ajustarEspaco(); } });
    // Escolha feita em outra aba.
    global.addEventListener('storage', function (e) {
      if (e.key !== CHAVE) { return; }
      if (escolha()) { fechar(); }
      avisarMudanca();
    });
  }

  global.Consentimento = { permiteMetricas: permiteMetricas, definir: definir, abrir: abrir, alturaFaixa: alturaFaixa };

  if (emIframe) { return; }
  if (doc.readyState === 'loading') { doc.addEventListener('DOMContentLoaded', iniciar); } else { iniciar(); }
})(window);
