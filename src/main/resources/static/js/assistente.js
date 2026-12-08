/**
 * Assistente de mercado, fixado no topo do Chat Locanas do gestor. Não é uma conversa do Chat Locanas: usa as
 * próprias rotas (/api/gestor/assistente). Pergunta e resposta entram na página só como texto, nunca como
 * HTML. O servidor mascara contatos, limita o uso e decide o que vai para a IA.
 */
(function (global) {
  'use strict';

  var SUGESTOES = ['Quando é a alta temporada?', 'Que diária usar no próximo mês?', 'Como está 2026?'];

  var S = { aberto: false, mensagens: [], restricao: null, enviando: false };

  function $(id) { return document.getElementById(id); }

  function elemento(tag, classe, texto) {
    var e = document.createElement(tag);
    e.className = classe;
    if (texto != null) { e.textContent = texto; }
    return e;
  }

  function bolha(m) {
    var doGestor = m.autor === 'GESTOR';
    var linha = elemento('div', 'flex ' + (doGestor ? 'justify-end' : 'justify-start'));
    var caixa = elemento('div', 'max-w-[85%] rounded-2xl px-3.5 py-2 text-sm leading-snug break-words ' +
      (doGestor ? 'bg-blue-600 text-white rounded-br-md' : 'bg-white border border-slate-200 text-slate-800 rounded-bl-md'));
    if (!doGestor) {
      caixa.appendChild(elemento('p', 'text-[10px] font-bold uppercase tracking-wide mb-1 ' + (m.origem === 'IA' ? 'text-violet-700' : 'text-slate-500'),
        m.origem === 'IA' ? 'Gerado por IA' : 'Resposta automática do sistema'));
    }
    caixa.appendChild(elemento('p', 'whitespace-pre-line', m.texto));
    caixa.appendChild(elemento('p', 'text-[10px] mt-1 text-right ' + (doGestor ? 'text-blue-100' : 'text-slate-400'),
      global.UI.dataHora(m.criadaEm)));
    linha.appendChild(caixa);
    return linha;
  }

  function render() {
    var area = $('assMensagens');
    area.textContent = '';
    if (!S.mensagens.length) {
      area.appendChild(elemento('p', 'text-center text-xs text-slate-500 mt-8',
        'Pergunte sobre temporada, diária, ocupação ou faturamento em Canasvieiras.'));
    }
    S.mensagens.forEach(function (m) { area.appendChild(bolha(m)); });
    if (S.enviando) { area.appendChild(elemento('p', 'text-xs text-slate-500', 'Preparando a resposta...')); }
    area.scrollTop = area.scrollHeight;
    var bloqueado = !!S.restricao || S.enviando;
    $('assTexto').disabled = !!S.restricao;
    $('assEnviar').disabled = bloqueado;
    $('assSugestoes').querySelectorAll('button').forEach(function (b) { b.disabled = bloqueado; });
    $('assLimpar').disabled = !S.mensagens.length || S.enviando;
    $('assRestricao').textContent = S.restricao || '';
    $('assRestricao').classList.toggle('hidden', !S.restricao);
  }

  async function carregar() {
    try {
      var r = await Api.get('/api/gestor/assistente');
      S.mensagens = r.mensagens;
      S.restricao = r.restricao;
      $('assAviso').textContent = r.aviso;
      render();
    } catch (e) {
      UI.toast('Não foi possível abrir o assistente: ' + e.message, 'erro');
    }
  }

  async function perguntar(texto) {
    if (S.enviando || S.restricao || !texto) { return; }
    S.enviando = true;
    render();
    try {
      var r = await Api.post('/api/gestor/assistente/perguntas', { texto: texto });
      S.mensagens.push(r.pergunta, r.resposta);
      $('assTexto').value = '';
    } catch (e) {
      // O texto continua no campo para o gestor tentar de novo.
      UI.toast(e.message, 'erro');
      if (e.status === 403) { S.enviando = false; await carregar(); }
    } finally {
      S.enviando = false;
      render();
      $('assTexto').focus();
    }
  }

  async function limpar() {
    var ok = await UI.confirmar({
      titulo: 'Apagar a conversa com o assistente?',
      corpoHtml: '<p class="text-sm">Todas as perguntas e respostas serão apagadas. Não dá para desfazer.</p>',
      confirmarTexto: 'Apagar', perigo: true
    });
    if (!ok) { return; }
    try {
      await Api.del('/api/gestor/assistente');
      S.mensagens = [];
      render();
    } catch (e) { UI.toast(e.message, 'erro'); }
  }

  function marcarItem() {
    var item = $('btnAssistente');
    item.classList.toggle('bg-blue-50', S.aberto);
    item.setAttribute('aria-current', S.aberto ? 'true' : 'false');
  }

  async function abrir() {
    if (!global.Auth || !Auth.isGestor()) { return; }
    S.aberto = true;
    marcarItem();
    global.SmartChat.mostrarAssistente();
    try { var u = new URL(location.href); u.search = '?assistente=1'; history.replaceState(null, '', u.toString()); } catch (e) { /* url opcional */ }
    render();
    await carregar();
  }

  /** Chamado pelo Chat Locanas quando outra tela toma o lugar do assistente. */
  function fechado() {
    S.aberto = false;
    marcarItem();
  }

  function iniciar() {
    if (!global.Auth || !Auth.isGestor()) { return; }
    var item = $('btnAssistente');
    item.classList.remove('hidden');
    item.classList.add('flex');
    item.addEventListener('click', abrir);
    $('assVoltar').addEventListener('click', function () { global.SmartChat.voltarParaLista(); });
    $('assLimpar').addEventListener('click', limpar);
    $('assForm').addEventListener('submit', function (e) { e.preventDefault(); perguntar($('assTexto').value.trim()); });
    $('assTexto').addEventListener('keydown', function (e) { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); $('assForm').requestSubmit(); } });
    SUGESTOES.forEach(function (s) {
      var b = elemento('button', 'shrink-0 whitespace-nowrap px-3 py-1.5 rounded-full border border-slate-300 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40', s);
      b.type = 'button';
      b.addEventListener('click', function () { perguntar(s); });
      $('assSugestoes').appendChild(b);
    });
  }

  global.Assistente = { abrir: abrir, fechado: fechado };
  document.addEventListener('DOMContentLoaded', iniciar);
})(window);
