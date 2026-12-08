# Mercado em Canasvieiras, fase 2: plano de implementação

> Executor: execução direta na sessão. O usuário faz os commits.

**Goal:** simulador anual, alertas de temporada e de preço (tela e sino) e assistente de mercado no Chat Locanas.

**Architecture:** o simulador é só front sobre a previsão existente; os alertas são calculados na hora para a
tela e gravados (sem repetição) para o sino; o assistente tem tabela, serviço, cliente de IA e rota próprios e
só divide a tela com o Chat Locanas.

**Spec:** `docs/superpowers/specs/2026-11-30-mercado-canasvieiras-design.md` (§6 Simulador, §7, §8)

## Global Constraints

- Alta temporada: janeiro a março; aviso quando faltam de 1 a 45 dias para 1º de janeiro.
- Preço: diária mais de 25% acima ou abaixo da referência do mês atual (provável, estratégia mercado).
- No máximo um aviso por gestor, tipo, imóvel e mês de referência.
- Assistente: só gestor e admin; histórico cifrado em repouso; 10 perguntas por minuto e 100 por dia;
  pergunta até 500 caracteres; resposta em texto puro até 1.500.
- Para a IA vão pergunta (e-mails e telefones mascarados), dados de mercado e características dos imóveis.
  Nunca título, descrição, endereço, nomes, hóspedes, receita nem preço do imóvel.
- Sem chave ou com falha da IA: resposta montada pelo sistema. Usuário suspenso, sem e-mail verificado ou com
  envio restrito no chat não pergunta; ainda lê e apaga o histórico.
- Texto de IA ou de usuário nunca vira HTML.

## Review Focus

1. Rotina roda duas vezes no mesmo dia: nenhuma notificação repetida (Task 2).
2. Imóvel sem preço, fora de Canasvieiras ou inativo: nenhum alerta (Task 2).
3. Pergunta com telefone e e-mail: nada disso é gravado nem enviado, nem depois como histórico (Task 3).
4. IA fora do ar, lenta ou devolvendo vazio: resposta do sistema, nunca erro na tela (Task 3).
5. Gestor apaga a conversa: some só a dele (Task 3).

---

### Task 1: simulador

**Files:** Create `static/js/simulador.js`; Modify `static/mercado.html`, `static/js/mercado.js`.
**Interfaces:** `Simulador.calcular(linhas)`: `linhas = [{mes: "2026-12", diaria, ocupacao}]` →
`{meses: [{mes, noites, receita}], noites, receita}`; `noites = round(dias do mês × ocupação / 100)`.
- [x] Conferir `calcular` com node (dez/2026, 400, 50% → 16 noites, 6.400; fev/2028, 100% → 29 noites; valores
  vazios, negativos ou acima de 100 são limitados).
- [x] Aba Simulador: referência da previsão como ponto de partida, edição por mês, preço atual em todos,
  voltar à referência, total ao lado da referência (mesma conta) e do faturamento típico de mercado.

### Task 2: alertas

**Files:** Create `V25__alertas_e_assistente.sql`, `model/AlertaMercadoEnviado`, repositório,
`service/AlertaMercadoService`, `service/AlertaMercadoJob`, `static/js/alertas-mercado.js`. Modify
`ImovelRepository` (`idsDeDonosDeImoveis()`), `MercadoController` (`GET /alertas`), `mercado.html`,
`dashboard.html`, `dashboard.js` (notificação com link do mercado), `dados-demonstracao.sql`.
**Interfaces:** `AlertaMercadoService.listar(Usuario): List<AlertaMercado>`;
`notificar(Long usuarioId): int`; `AlertaMercado(tipo, imovelId, mesReferencia, titulo, mensagem, link)`.
- [x] Testes (relógio controlado, H2): 01/12 avisa alta temporada, 01/11 e 05/01 não; 25,0% não avisa e 25,6%
  avisa, acima e abaixo; itens 1 e 2; usuário inativo ou cliente não recebe; mês novo gera aviso novo.

### Task 3: assistente (servidor)

**Files:** Create `model/AssistenteMensagem` + enums, `security/AssistenteTextoConverter`, repositório,
`service/assistente/{AssistenteIa, GroqAssistenteIa, ContextoDoAssistente, RespostasDoSistema,
AssistenteMercadoService}`, `controller/AssistenteController`, `dto/AssistenteDtos`. Modify textos
provisórios, `DataDeletionExecutor` (javadoc), testes de conversores e inventário de rotas.
**Interfaces:** `GET /api/gestor/assistente`, `POST /api/gestor/assistente/perguntas {texto}`,
`DELETE /api/gestor/assistente`; `AssistenteIa.responder(String contexto, List<Turno> historico,
String pergunta): String` (lança `IaIndisponivelException`).
- [x] Testes: coluna cifrada no banco; itens 3, 4 e 5; contexto sem título, rua, CEP, preço; limite por minuto;
  restrições; cliente 403.

### Task 4: assistente (tela) e textos de privacidade

**Files:** Create `static/js/assistente.js`; Modify `smartchat.html`, `smartchat.js`, `perfil.html`.
- [x] Item fixo no topo só para gestor, aviso de envio à IA, rótulo "IA" ou "sistema", sugestões, limpar com
  confirmação, `textContent` apenas.

### Task 5: verificação

- [x] `mvn -B clean test`; app em PostgreSQL temporário (V25), demonstração duas vezes, navegador no desktop e
  375 px; limpar temporários.
