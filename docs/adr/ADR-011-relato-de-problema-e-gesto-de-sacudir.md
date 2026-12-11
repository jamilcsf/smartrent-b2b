# ADR-011 — Relato de problema (bug) e o gesto de sacudir o celular

**Status:** Aceita
**Data:** 2026-12-10
**Contexto do projeto:** SmartRent B2B — Projeto Aplicado IV, UniSENAI/ADS

---

## Contexto

Quem encontra um erro no site não tinha por onde avisar: a única "denúncia" existente é a de mensagem do SmartChat (ADR-008/010), que serve à
moderação e não a bugs. Pediu-se algo no estilo do Instagram: **sacudir o celular abre o relato de problema**. O site é web (HTML + JavaScript puro),
não um aplicativo nativo, então o gesto precisa funcionar no navegador.

## Decisões

### 1. Três formas de abrir o mesmo formulário (`js/reportar-bug.js`)

1. **Sacudir** (celular e tablet): detector de aceleração sobre `devicemotion`.
2. **Link "Reportar problema"** no rodapé de toda página (ou um botão redondo discreto nas telas sem rodapé). Serve ao computador, a quem desligou o gesto
   e a aparelhos sem sensor. O gesto **nunca é o único caminho**.
3. `window.ReportarBug.abrir()` para outras partes do front.

O script é **autossuficiente**: carrega o próprio CSS e não depende de `ui.js`, `api.js` nem do Tailwind, para valer em qualquer página (inclusive login e
cadastro, onde muita gente encontra o problema). Não roda dentro de iframe (o mapa de calor do admin exibe o site dentro de um).

### 2. Detector de sacudida: impulso da mão, não diferença entre leituras

O primeiro desenho comparava leituras vizinhas do acelerômetro com um limite fixo. Os testes mostraram que **não disparava numa sacudida firme**: a 60 leituras
por segundo a diferença entre duas leituras fica perto de 10 m/s², abaixo do limite. O desenho final:

- estima a gravidade com um filtro passa-baixa dependente do tempo (`tau` = 150 ms) e fica com o **impulso** = leitura − gravidade (a inclinação lenta do
  aparelho não conta);
- conta um **pico** a cada vez que o impulso cruza 11 m/s² para cima (com espaçamento mínimo de 90 ms);
- dispara com **4 picos em 1,3 s** e depois fica em **pausa de 4 s**;
- medidas simuladas: parado e caminhando (3 a 7 m/s²) **não** disparam; sacudida de amplitude 14 a 25 m/s² dispara em ~0,4 s; um único tranco e um balanço
  lento (inverte a cada 700 ms) não disparam; sacudir sem parar por 3,5 s abre uma vez só.

Ao abrir por sacudida o aparelho vibra (`navigator.vibrate`, onde existe) e o subtítulo do formulário explica por que ele abriu. A leitura é ignorada com a aba
oculta ou com o formulário já aberto. **Os limites são parâmetros** de `criarDetector` e devem ser ajustados com teste em aparelhos reais (ver Pendente).

### 3. Permissão do sensor e escolha da pessoa

- **Android/Chrome:** o sensor já vem liberado.
- **iOS/Safari:** `DeviceMotionEvent.requestPermission()` só funciona dentro de um toque e só em HTTPS. Por isso aparece **um convite único** ("Ativar" / "Agora
  não"). A escolha fica em `localStorage` (`smartrent.shake` = `on` | `off`). Com `on`, a permissão é renovada no primeiro toque da página (o Safari volta a pedir
  a cada sessão). Nunca se chama `requestPermission` sem toque.
- O formulário, em aparelho de toque, tem a caixa **"Abrir este formulário quando eu sacudir o celular"** para ligar e desligar o gesto. Sacudir sem querer é o
  maior incômodo desse tipo de recurso; por isso o gesto é desligável e exige vários picos.
- `prefers-reduced-motion` desliga as animações do formulário.

### 3.1. Acessibilidade

Diálogo modal (`role="dialog"`, `aria-modal`, `aria-labelledby`), foco preso no formulário, Esc fecha, foco volta ao elemento anterior, erros em `role="alert"`,
campos com rótulo, texto de 16 px (sem zoom do iOS) e, em telas estreitas, formulário em "folha" ancorada embaixo.

### 4. O que é coletado (e o que nunca é)

| Coletado | Nunca coletado |
|---|---|
| tipo (Visual, Não funciona, Lento ou travando, Outro) | gravação de tela ou vídeo |
| texto escrito pela pessoa (10 a 1000 caracteres, sem controle/HTML interpretado) | IP (usado só em memória para o limite de envios) |
| caminho da página (`/imoveis/123` vira `/imoveis/{id}`; sem query/fragmento) | senhas, cookies e o que foi digitado em campos de texto (saem cobertos na captura) |
| classe do aparelho (celular/tablet/computador) e tamanho da tela | histórico de navegação, captura de páginas com dados pessoais ou conversas |
| user-agent do navegador, **truncado em 200 caracteres** | |
| papel e usuário **só se a pessoa estiver logada** (o formulário avisa antes de enviar) | |
| origem: `SHAKE` ou `MENU` (mede se o gesto é usado) | |
| **captura de tela opcional** da parte visível da página (JPEG, até 720 px de largura), com prévia e caixa "Anexar" que a pessoa pode desmarcar | |

Tabela `relatorios_bug` (migration **V27**). A descrição e o contexto não mudam depois de gravados; só a triagem (`status`, `nota_admin`, `tratado_por`).

### 4.1. Captura de tela (V28, `relatorios_bug_capturas`)

- **Quando:** ao abrir o formulário (sacudindo ou pelo link), **antes** de ele aparecer, para a imagem mostrar o que a pessoa via. O formulário só abre depois da foto
  (limite de 6 s; se falhar ou demorar, o relato segue só com o texto).
- **Como:** `html2canvas` 1.4.1 (MIT), **vendorizado** em `static/js/vendor/` (sem CDN de terceiros) e carregado só quando o formulário abre. Tira a parte visível
  da tela (`x/y/width/height` da janela), em escala até 720 px de largura, JPEG qualidade 0,6 (0,35 se passar do teto). É uma **reconstrução da página pelo navegador**, não uma
  gravação da tela do sistema (a API `getDisplayMedia` não existe em celulares): elementos que o navegador não consegue desenhar (alguns vídeos, imagens de outra origem sem
  CORS) saem em branco.
- **Privacidade:** nunca em `smartchat`, `login`, `cadastro`, `perfil`, `comunicados`, `verificar-email`, `confirmar-email` e `cancelar-exclusao` (a pessoa vê o aviso). No clone
  usado para desenhar, todo campo de texto preenchido vira `••••••`; o próprio formulário e os avisos ficam fora da imagem; a página pode marcar `data-srb-ignorar`. A
  **prévia aparece no formulário** e a caixa "Anexar a captura da tela" vem marcada, mas a pessoa pode desmarcar.
- **Servidor (`CapturaDeTela`):** a imagem é entrada não confiável. Só JPEG/PNG **pelo conteúdo** (não pelo prefixo), até 500 KB, 4000 px de lado e 4 milhões de pixels
  (checados **antes** de decodificar, contra bomba de descompressão); é **recodificada como JPEG novo, sem metadados**, e PNG transparente ganha fundo branco. Imagem inválida
  não derruba o relato: grava sem ela e a resposta traz `capturaAnexada: false`.
- **Leitura:** tabela própria (a lista do painel nunca carrega os bytes); `GET /api/admin/bugs/{id}/captura` só do ADMIN, `image/jpeg`, `nosniff`, CSP `default-src 'none'; sandbox`
  e cache privado. O painel busca a imagem com o token e a mostra por um endereço temporário do navegador.

### 5. API e segurança

- **`POST /api/bugs` é público de propósito** (quem tem um bug pode nem conseguir entrar). O token, se houver, só identifica quem relatou; **o papel nunca vem do
  corpo**. Se o token estiver vencido, o front repete o envio como visitante, para um relato não se perder por sessão expirada.
- Entrada **nunca confiada**: texto limpo e limitado, categoria validada, origem desconhecida vira `MENU`, página fora do padrão é descartada, tela absurda
  vira nulo, hora do servidor.
- **Limite de envios:** 5 por IP em 10 minutos e 10 por conta por hora (`LimitadorDeTaxa`), resposta 429.
- **Triagem em `/api/admin/bugs`** (`GET` lista com busca/filtros/paginação, `GET /resumo`, `GET /{id}/captura`, `PATCH /{id}`), coberta pela regra `/api/admin/**` → só `ADMIN`
  (visitante 401, cliente e gestor 403). `InventarioDeRotasTest` ganhou `BugController` (PÚBLICA) e `BugAdminController` (ADMIN).
- No painel, **todo texto do relato entra escapado** (um `<img onerror>` enviado como relato aparece como texto e não executa).

### 6. Painel de admin: aba **Bugs**

Totais por situação (Novo, Em análise, Resolvido, Descartado) e quantos relatos vieram do gesto; lista com busca (texto ou página), filtros de situação e tipo,
paginação. **Clicar num relato abre o detalhe completo**: texto inteiro, situação, tipo, como abriu, data, página (com link), aparelho e tela, navegador (resumo + user-agent completo), quem enviou
(ou "Anônimo"), última triagem, a **captura de tela** (clique abre em tamanho real) e a triagem (situação + nota interna). O cartão da lista mostra os selos "Sacudiu o celular" e "Com captura".

## Consequências

- Limite técnico: é um site, não um app. O gesto só funciona **com o site aberto no navegador**; não vale em segundo plano nem com a tela bloqueada.
- O formulário aparece em todas as páginas exceto `index.html` (só redireciona). `CT1299` garante isso.
- A captura é uma reconstrução da página feita pelo navegador (`html2canvas`): pode divergir do que se via (vídeos, imagens sem CORS, fontes). Em página muito pesada a foto leva
  alguns segundos antes de o formulário abrir.
- Sem tela de "meus relatos" nem resposta ao autor: o relato anônimo não tem para quem responder; para logados fica como evolução.

## Pendente

- **Jurídico:** texto definitivo do aviso de privacidade do formulário e prazo de retenção dos relatos (hoje não há rotina de retenção; os textos do formulário são provisórios, como os demais pendentes de revisão jurídica).
- **Teste em aparelhos reais** (iPhone/Safari e Android/Chrome): os limites do detector foram validados com leituras simuladas e o fluxo, no navegador de desenvolvimento.
- Notificar o administrador quando chega relato novo (hoje ele vê o contador "Novos" na aba); retenção das capturas (hoje ficam enquanto o relato existir).
