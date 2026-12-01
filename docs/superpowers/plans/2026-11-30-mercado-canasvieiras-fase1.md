# Mercado em Canasvieiras, fase 1: plano de implementação

> Executor: execução direta na sessão (superpowers:executing-plans). Sem commits sem pedido do usuário.

**Goal:** dados de mercado no banco, previsão de 12 meses reproduzível, sugestão de preço baseada neles,
páginas Mercado e Metodologia e demonstração em Canasvieiras.

**Architecture:** migrations com dados de referência lidos por um repositório JDBC; motor puro em
`service.mercado`; um serviço orquestra mercado + IA e atende a sugestão em lote e a rota legada.

**Tech Stack:** Java 17, Spring Boot 3, `JdbcClient`, Flyway, H2 nos testes, JavaScript puro, Chart.js.

**Spec:** `docs/superpowers/specs/2026-11-30-mercado-canasvieiras-design.md`

## Global Constraints

- Estratégias: OCUPAR 0,90 · MERCADO 1,00 · PREMIUM 1,15. IA: ajuste máximo ±15% da referência.
- Cenários: CONSERVADOR (diária 2025, ocupação −6,8 p.p., faturamento × ocupação cenário/2025);
  PROVAVEL (diária ×1,082, ocupação −6,8, faturamento ×0,969); OTIMISTA (diária ×1,082, ocupação 2025,
  faturamento ×1,082). Parâmetros vêm da variação 2026×2025 gravada no banco.
- Mês de referência da diária única: mês de (hoje + 15 dias).
- Origem de cada valor: `PUBLICADO`, `LIDO_DO_GRAFICO`, `DERIVADO`.
- Páginas HTML sem números de mercado; dados só por API restrita a gestor/admin.
- Records como DTO, injeção por construtor, front sem framework. PDF do relatório fora do repositório.

## Review Focus

1. Bairro escrito como " CANASVIEIRAS " vale; bairro Canasvieiras em outra cidade não vale (Task 2).
2. Imóvel com 0 quartos ou quartos nulos cai em studio/1 (Task 2).
3. Tabelas de mercado vazias: "sem dados", nunca erro 500 (Tasks 2 e 3).
4. IA devolve valor fora de ±15% ou inutilizável: limita e sinaliza, ou fica a referência (Task 3).
5. Virada de ano: 20/12 + 15 dias usa janeiro; 12 meses a partir de dezembro atravessam o ano (Tasks 2 e 3).

---

### Task 1: dados de mercado

**Files:** Create `db/migration/V23__mercado_canasvieiras.sql` (tabelas `mercado_*` e dados);
`V24__origem_do_preco_por_mercado.sql` (aceita `MODELO_MERCADO` em `sugestoes_preco.origem_calculo` e
`MERCADO` em `historico_preco.origem`); `repository/MercadoRepository.java`; `service/mercado/DadosMercado.java`.
Test `repository/MercadoRepositoryTest.java` (executa a V23 em H2 modo PostgreSQL).

**Interfaces:** `MercadoRepository.carregar(): Optional<DadosMercado>`; `serie(): List<LinhaMensal>`,
`bairros()`, `fontes()`, `indicadores()`, `anuais()`, `quartos()`, `variacoes()`.

- [x] Testes: soma do faturamento de 2025 = 52.238 (±5); 33 linhas mensais (12+12+9); diária jan/2025 = 696
  `PUBLICADO`; ocupação set/2026 = 48,1; 3 grupos (anúncios somam 955); 20 bairros, Canasvieiras em 10º;
  tabelas vazias → `Optional.empty()`.
- [x] Ver falhar, implementar, ver passar (`mvn -B test -Dtest=MercadoRepositoryTest`).

### Task 2: motor de previsão

**Files:** Create em `service/mercado/`: `GrupoQuartos`, `Cenario`, `Estrategia`, `MotorPrevisao`,
`LocalidadeCoberta`. Test `service/MotorPrevisaoTest.java`.

**Interfaces:** `GrupoQuartos.de(Integer)`; `LocalidadeCoberta.cobre(Imovel): boolean`,
`tipoAproximado(TipoImovel): boolean`; `MotorPrevisao.prever(DadosMercado, GrupoQuartos, Estrategia,
YearMonth inicio, int meses): List<PrevisaoMes>`; `PrevisaoMes(mes, Map<Cenario, Valores> cenarios,
BigDecimal diariaBase2025)`; `Valores(diaria, ocupacao, faturamento)`;
`MotorPrevisao.fatorSazonalidade(DadosMercado, int mes): BigDecimal`.

- [x] Testes com valores exatos: jan, 2 quartos, mercado, provável → diária 696×558/466×1,082 = 901,75;
  ocupação 93,2+2,2−6,8 = 88,60; faturamento 12.340×62.288/52.238×0,969 = 14.257,94 (±0,02).
  Premium = diária ×1,15, sem mudar ocupação e faturamento. Cenários ordenados nos 12 meses e 3 grupos.
  Ocupação limitada a 0–100. Itens 1, 2 e 5 do Review Focus.
- [x] Ver falhar, implementar, ver passar.

### Task 3: sugestão de preço com mercado

**Files:** Create `service/mercado/ReferenciaPreco.java`, `service/PrecificacaoMercadoService.java`.
Modify `PricingSuggestionService` (`ajustar`), `GroqPricingSuggestionProvider`, `PrecificacaoLoteService`,
`SugestaoPrecoService`, DTOs do lote, `PrecificacaoGestorController`, `OrigemCalculoPreco`, `OrigemPreco`,
`js/ia-preco.js`, `dashboard.html`. Delete `GroqApiClient.java`. Tests `PrecificacaoMercadoServiceTest`,
atualizar `PrecificacaoIaTest`, `SugestaoPrecoServiceTest`.

**Interfaces:** `PricingSuggestionService.ajustar(Imovel, ReferenciaPreco): Sugestao`;
`PrecificacaoMercadoService.referencia(Imovel, Estrategia, YearMonth): Optional<ReferenciaPreco>`;
`.sugerir(Imovel, Estrategia): SugestaoPreco…Resultado`; `.sugerir(Imovel, Estrategia, YearMonth)`;
`.mesDeReferencia(): YearMonth`. Resultado: `valor, justificativa, modelo, origem, referencia (nulo fora
da cobertura), ajustePercentual, ajusteLimitado`.

- [x] Testes: IA +40% → valor = referência×1,15, `ajusteLimitado`; IA −40% → ×0,85; IA fora → referência,
  `MODELO_MERCADO`, ajuste 0; fora de Canasvieiras → delega a `sugerir`; legado fora de cobertura com IA
  fora → base +10% (`FALLBACK_REGRA_NEGOCIO`); prompt de ajuste sem dados sensíveis; itens 3, 4 e 5.
- [x] Ver falhar, implementar, rodar a suíte inteira.

### Task 4: API e páginas

**Files:** Create `dto/MercadoDtos.java`, `service/MercadoService.java`, `controller/MercadoController.java`,
`static/mercado.html`, `static/metodologia.html`, `static/js/mercado.js`, `static/js/metodologia.js`.
Modify `js/navegacao.js`, `js/admin.js` (nomes de página), `InventarioDeRotasTest`.
Tests `controller/MercadoAutorizacaoTest.java`, `service/MercadoServiceTest.java`.

**Interfaces:** `GET /api/gestor/mercado` (painel, com teste retrospectivo e fontes);
`GET /api/gestor/mercado/previsao?imovelId=&estrategia=`.

- [x] Testes: visitante 401, cliente 403, gestor 200; imóvel alheio 404; fora de cobertura →
  `disponivel=false` com motivo; retrospectivo calcula erro de "repetir 2025" e do cenário provável em
  jan–set/2026.
- [x] Implementar API; depois páginas (texto de usuário sempre escapado, "≈" em valores não publicados).

### Task 5: demonstração

**Files:** Modify `scripts/dados-demonstracao.sql` (10 imóveis em Canasvieiras, studio a 3+; reservas
dez/2025–mar/2027 pela ocupação do banco; mantém contas, reserva do cliente no imóvel 3 em 10/02/2027,
uma pendente, uma cancelada e o bloqueio de 24–26/12/2026 no imóvel 1).

- [x] Rodar em PostgreSQL (banco próprio `smartrent_mercado`): sem sobreposição de reservas ativas;
  ocupação mensal passada a ±10 p.p. do relatório.

### Task 6: verificação

- [x] `mvn -B test` inteiro passando.
- [x] App em `SERVER_PORT=8082` com o banco próprio (valida V23/V24 no PostgreSQL), conferir no navegador
  Mercado, Previsão, sugestão em lote, desktop e 375 px, console sem erros. Apagar o banco ao final.
