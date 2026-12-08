/**
 * Compartilhamento do anúncio: botões "Compartilhar" e "Copiar link".
 *
 * "Compartilhar" abre uma caixa flutuante com os destinos de envio. São apenas
 * links que o próprio visitante abre para mandar o endereço do anúncio a quem
 * quiser; nada é enviado pela plataforma e o contato com o anfitrião continua
 * sendo só pelo Chat Locanas.
 */
(function (global) {
  'use strict';

  var DESTINOS = [
    { nome: 'WhatsApp', imagem: '/img/mensageiro-verde.svg',
      link: function (url, titulo) { return 'https://wa.me/?text=' + encodeURIComponent(titulo + ' ' + url); } },
    // Gmail no navegador: um link mailto: não faz nada em computador sem programa de e-mail configurado.
    { nome: 'Gmail', imagem: '/img/email.svg',
      link: function (url, titulo) {
        return 'https://mail.google.com/mail/?view=cm&fs=1&su=' + encodeURIComponent(titulo) +
               '&body=' + encodeURIComponent(titulo + '\n\n' + url);
      } },
    { nome: 'Telegram', imagem: '/img/telegram.svg',
      link: function (url, titulo) {
        return 'https://t.me/share/url?url=' + encodeURIComponent(url) + '&text=' + encodeURIComponent(titulo);
      } },
    { nome: 'Facebook', imagem: '/img/facebook.svg',
      link: function (url) { return 'https://www.facebook.com/sharer/sharer.php?u=' + encodeURIComponent(url); } },
    { nome: 'X', imagem: '/img/x.svg',
      link: function (url, titulo) {
        return 'https://twitter.com/intent/tweet?url=' + encodeURIComponent(url) + '&text=' + encodeURIComponent(titulo);
      } }
  ];

  var BOTAO = 'inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 border border-slate-300 ' +
              'hover:bg-slate-50 px-3 py-1.5 rounded-lg transition focus:outline-none focus:ring-2 focus:ring-blue-500';
  var ITEM = 'flex flex-col items-center gap-1.5 p-2 rounded-xl text-[11px] font-semibold text-slate-700 ' +
             'hover:bg-slate-100 focus:outline-none focus:ring-2 focus:ring-blue-500';

  /** Endereço público do anúncio, sem parâmetros que estejam na barra do navegador. */
  function linkDoAnuncio(imovel) {
    return location.origin + '/imoveis/' + encodeURIComponent(imovel.id);
  }

  function bolinha(cor, conteudo) {
    return '<span class="w-10 h-10 rounded-full flex items-center justify-center text-white text-lg font-bold ' + cor + '">' +
           conteudo + '</span>';
  }

  function icone(nome) {
    return '<i data-lucide="' + nome + '" class="w-5 h-5"></i>';
  }

  /** HTML dos botões e da caixa (fechada). Depois de inserir no DOM, chame {@link ativar}. */
  function montar(imovel) {
    var url = linkDoAnuncio(imovel);
    var titulo = String(imovel.titulo || 'Anúncio Locanas');
    var escapar = global.ImovelDetalhe.escapar;

    var destinos = DESTINOS.map(function (d) {
      return '<a class="' + ITEM + '" data-destino href="' + escapar(d.link(url, titulo)) + '"' +
             ' target="_blank" rel="noopener noreferrer">' +
             '<img src="' + d.imagem + '" alt="" class="w-10 h-10">' + d.nome + '</a>';
    }).join('');

    // O menu do próprio sistema (outros aplicativos) só existe em alguns navegadores.
    if (navigator.share) {
      destinos += '<button type="button" id="btnMaisOpcoes" class="' + ITEM + '">' +
                  bolinha('bg-slate-400', icone('ellipsis')) + 'Mais opções</button>';
    }

    return '<div class="flex gap-2 sm:ml-auto">' +
             '<div class="sm:relative" id="areaCompartilhar">' +
               '<button type="button" id="btnCompartilhar" aria-haspopup="dialog" aria-expanded="false" ' +
               'aria-controls="caixaCompartilhar" class="' + BOTAO + '">' +
                 '<i data-lucide="share-2" class="w-3.5 h-3.5"></i> Compartilhar</button>' +
               '<div id="caixaCompartilhar" role="dialog" aria-label="Compartilhar anúncio" ' +
               'class="hidden absolute z-30 mt-2 left-4 right-4 sm:left-auto sm:right-0 sm:w-72 bg-white ' +
               'border border-slate-200 rounded-2xl shadow-xl p-3">' +
                 '<p class="text-xs font-bold text-slate-800 px-1 mb-2">Enviar este anúncio por</p>' +
                 '<div class="grid grid-cols-3 gap-1">' + destinos + '</div>' +
               '</div>' +
             '</div>' +
             '<button type="button" id="btnCopiarLink" class="' + BOTAO + '">' +
               '<i data-lucide="link" class="w-3.5 h-3.5"></i> Copiar link</button>' +
           '</div>';
  }

  /** Copia para a área de transferência; o textarea cobre acesso por HTTP, onde não há navigator.clipboard. */
  function copiarTexto(texto) {
    function peloTextarea() {
      var campo = document.createElement('textarea');
      campo.value = texto;
      campo.setAttribute('readonly', '');
      campo.style.position = 'fixed';
      campo.style.opacity = '0';
      document.body.appendChild(campo);
      campo.select();
      var ok = false;
      try { ok = document.execCommand('copy'); } catch (e) { /* tratado pelo retorno */ }
      campo.remove();
      return ok ? Promise.resolve() : Promise.reject(new Error('cópia indisponível'));
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      return navigator.clipboard.writeText(texto).catch(peloTextarea);
    }
    return peloTextarea();
  }

  function copiarLink(url) {
    copiarTexto(url).then(function () {
      global.UI.toast('Link do anúncio copiado.');
    }).catch(function () {
      global.prompt('Não foi possível copiar automaticamente. Copie o link:', url);
    });
  }

  /** Liga os botões inseridos por {@link montar}. Devolve a função que remove os ouvintes do documento. */
  function ativar(raiz, imovel) {
    var area = raiz.querySelector('#areaCompartilhar');
    if (!area) { return function () {}; }
    var botao = area.querySelector('#btnCompartilhar');
    var caixa = area.querySelector('#caixaCompartilhar');
    var url = linkDoAnuncio(imovel);

    function aberta() { return !caixa.classList.contains('hidden'); }

    function alternar(abrir) {
      caixa.classList.toggle('hidden', !abrir);
      botao.setAttribute('aria-expanded', String(abrir));
    }

    function aoClicarFora(e) {
      if (aberta() && !area.contains(e.target)) { alternar(false); }
    }

    function aoTeclar(e) {
      if (!aberta()) { return; }
      if (e.key === 'Escape') { alternar(false); botao.focus(); }
      // Com a caixa aberta, as setas não trocam a foto por trás dela.
      else if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') { e.preventDefault(); }
    }

    botao.addEventListener('click', function () { alternar(!aberta()); });
    caixa.querySelectorAll('[data-destino]').forEach(function (a) {
      a.addEventListener('click', function () { alternar(false); });
    });
    var mais = caixa.querySelector('#btnMaisOpcoes');
    if (mais) {
      mais.addEventListener('click', function () {
        alternar(false);
        navigator.share({ title: imovel.titulo, text: imovel.titulo, url: url }).catch(function (e) {
          if (e && e.name === 'AbortError') { return; } // a pessoa fechou o menu
          copiarLink(url);
        });
      });
    }
    raiz.querySelector('#btnCopiarLink').addEventListener('click', function () { copiarLink(url); });

    document.addEventListener('click', aoClicarFora);
    // Fase de captura: precisa rodar antes do atalho de setas da galeria.
    document.addEventListener('keydown', aoTeclar, true);
    return function () {
      document.removeEventListener('click', aoClicarFora);
      document.removeEventListener('keydown', aoTeclar, true);
    };
  }

  global.Compartilhar = { montar: montar, ativar: ativar };
})(window);
