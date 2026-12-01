# Mercado em Canasvieiras: dados, análise preditiva e fontes

Data: 30/11/2026 · Situação: **aprovado**. Fases 1 e 2 implementadas e verificadas em 01/12/2026; fase 3 pendente.

Acréscimos feitos na implementação da fase 1: origem `MODELO_MERCADO` na sugestão e `MERCADO` no histórico
de preço (migration `V24`), para não registrar como IA um valor calculado sem ela; menu só com ícones em
telas médias (o item "Mercado" fazia o cabeçalho do admin quebrar).

Decisões tomadas na implementação da fase 2, aprovadas pelo usuário em 01/12/2026:

- O simulador mostra, além da conta diária × noites com a referência, o faturamento típico (mediana) e avisa
  que a conta fica bem acima dele (80% num imóvel de 2 quartos): a ocupação da fonte considera só noites
  abertas, e a diária é média enquanto o faturamento típico é mediana.
- O preço da diária do imóvel **não** é enviado à IA do assistente; o bairro também não, só se está em
  Canasvieiras.
- E-mail não verificado também impede perguntar ao assistente, como no envio do SmartChat.
- O histórico é gravado já com e-mails e telefones mascarados.
- A altura do chat em telas pequenas passou a descontar o cabeçalho de duas linhas (o campo ficava cortado).

Junção com a `main` (PR #24, `ContextoDadosService`), decisão do usuário em 01/12/2026: o ajuste de ±15%
recebe também os dados da plataforma (histórico do imóvel e anúncios semelhantes, 90 dias). A instrução à
IA diz que eles não substituem a referência nem justificam ajuste só por época ou tamanho, e a página de
metodologia declara o envio.

Marcação usada: **[U]** decisão do usuário; **[C]** escolha de quem escreveu o documento, a confirmar.

## 1. Intenção

Usar o relatório "Panorama — Canasvieiras" (Seazone) para popular o SmartRent B2B e fazer a
sugestão de preço levar em conta sazonalidade e tamanho do imóvel, com fontes citadas.

Hoje:

- `GroqPricingSuggestionProvider` envia à IA só atributos do imóvel e a data; devolve uma diária.
- `GET /api/precificacao/sugerir` usa o `GroqApiClient`, não implementado: sempre aplica +10%.
  Nenhuma tela chama essa rota.
- `fator_sazonalidade` e `fator_microgeografia` existem e nunca são preenchidos (RF08).

## 2. Metas e não metas

Metas: previsão reproduzível e testável; 12 meses com faixa de incerteza; origem de cada número
conhecida (publicado, lido do gráfico ou derivado); funcionar sem chave de IA.

Não metas **[U]**: previsão fora de Canasvieiras; mudar o preço das reservas (o calendário é só
orientação). Não metas **[C]**: coletar dados do Airbnb; treinar modelo de ML (há só agregados
mensais); preencher o formulário de cadastro da Seazone.

Seria um fracasso: número inventado apresentado como dado de mercado, ou previsão apresentada
como promessa de resultado.

## 3. Fontes

| Id | Fonte | Uso |
|----|-------|-----|
| F1 | Seazone, "Relatório Panorama — Canasvieiras", dados de jan/2023 a set/2026, atualizado em 20/10/2026, consultado em 30/11/2026. Anúncios públicos do Airbnb coletados pela Seazone. https://seazone.com.br/lps/panorama/relatorio/sc/florianopolis/canasvieiras | Cálculo e painel |
| F2 | FGV, "Impactos e benefícios econômicos do Airbnb no Brasil", edição 2026 (dados de 2025), pesquisa a pedido do Airbnb, p. 19. https://projetos.fgv.br/sites/default/files/2026-09/relatorio-airbnb-fgv-2026-dados-2025_v11.pdf | Só contexto **[U]** |
| F3 | Airbnb Newsroom, 26/08/2026. https://news.airbnb.com/br/em-florianopolis-impacto-economico-do-airbnb-chega-a-r-5-bilhoes-indica-fgv | Só contexto |

F2, Florianópolis 2025: impacto de R$ 5,05 bi (+7,5% sobre 2024), PIB R$ 2,86 bi, 31.597 postos de
trabalho, renda R$ 1,41 bi, tributos diretos R$ 416,0 milhões. Não há recorte de Canasvieiras.

Limites a declarar: F1 não é publicação do Airbnb; só cobre Airbnb (sem Booking e reservas
diretas); diária sem limpeza e antes da comissão, e o preço de calendário pode ficar cerca de 5%
acima do pago; é número de mercado, não estimativa de um imóvel. Não foi encontrada licença de
reuso: o relatório é liberado por cadastro. Por isso o acesso é restrito **[U]**, o PDF **não** entra
no repositório **[C]** e uso comercial pede autorização da Seazone.

## 4. Dados gravados

Migration `V23` **[C]**, tabelas de mercado (valem também em produção **[U]**): fonte; série mensal
(ano, mês, faturamento típico, ocupação, diária, origem de cada valor); recorte anual por quartos;
resumo anual; ranking de bairros (só contexto no painel). Atualizar dados = nova migration **[C]**.

Origem do valor: `PUBLICADO`, `LIDO_DO_GRAFICO` ou `DERIVADO`.

- Publicado: faturamento mensal de 2025 (12 meses), resumos anuais, recortes por quartos,
  variações entre anos, set/2026, verão 2025/26, ranking (20 bairros visíveis no PDF).
- Lido do gráfico **[U]**: diária e ocupação mensais de 2023, 2025 e 2026 (jan–set). Os gráficos
  são vetoriais no PDF; a posição dos pontos dá erro de cerca de 0,5 p.p. na ocupação (conferido
  nos 12 rótulos de 2025) e de poucos reais na diária (conferido com os rótulos R$ 696, R$ 611,
  R$ 263 e R$ 200). Calibrar pelos rótulos impressos; linhas tracejadas (2023) exigem mais cuidado.
- A média simples das ocupações mensais de 2025 (cerca de 61%) difere do anual publicado
  (69,8%). Nunca recalcular o anual a partir dos meses; mostrar o publicado.
- 2024 não tem série mensal (coleta parcial em fevereiro).

## 5. Motor de previsão (híbrido) **[U]**

Calculado em Java, sem IA. Grupos q: studio/1 (0 ou 1 quarto), 2, 3+ quartos. Mês m: 12 meses a
partir do mês atual **[C]**, cada um baseado no mesmo mês de 2025. O relatório cobre apartamentos e
casas inteiros; para os outros tipos (pousada, chalé etc.) a tela avisa que a referência é
aproximada **[C]**. O calendário mostra referência × estratégia, sem o ajuste da IA **[C]**; a
sugestão de diária mostra a referência e o ajuste separados.

Razões derivadas de 2025 **[U]**: grupo ÷ mercado.

| Grupo | Diária | Faturamento | Ocupação (p.p.) | Anúncios |
|-------|--------|-------------|-----------------|----------|
| Studio/1 | 346/466 | 44.616/52.238 | −0,4 | 516 |
| 2 | 558/466 | 62.288/52.238 | +2,2 | 333 |
| 3+ | 926/466 | 83.530/52.238 | −5,5 | 106 |

Cenários **[U]** (faixa) com parâmetros **[C]**:

| Cenário | Diária | Ocupação | Faturamento (sobre 2025) |
|---------|--------|----------|--------------------------|
| Conservador | 2025 | 2025 − 6,8 p.p. | × (ocupação do cenário ÷ ocupação 2025) |
| Provável | 2025 × 1,082 | 2025 − 6,8 p.p. | × 0,969 (−3,1% publicado) |
| Otimista | 2025 × 1,082 | 2025 | × 1,082 |

- diária(m,q,s) = diária2025(m) × razão_diária(q) × fator(s)
- ocupação(m,q,s) = ocupação2025(m) + delta(q) + delta(s), limitada a 0–100
- faturamento(m,q,s) = faturamento2025(m) × razão_faturamento(q) × fator(s)

Faturamento típico é mediana e não equivale a diária × ocupação × dias; a tela diz isso.
As variações de 2026 são de jan–set e aplicadas a todos os meses (hipótese declarada).

Estratégia escolhida pelo gestor **[U]**, percentuais **[C]**: ocupar mais −10%; mercado 0%;
premium +15%. São regra do SmartRent, não dado da Seazone.

Papel da IA: a partir da referência já com a estratégia, ajusta em no máximo ±15% **[C]** por
banheiros, vagas, área, capacidade e comodidades, e justifica. Valor fora da faixa é limitado e
sinalizado. Sem IA: ajuste zero, com justificativa montada pelo sistema.

Diária única sugerida **[C]**: o imóvel só tem um preço, então a sugestão vale para o mês de
(hoje + 15 dias), com o mês escrito na tela e o calendário ao lado.

Integração **[C]**: o motor alimenta a sugestão em lote e substitui o caminho legado
(`/api/precificacao/sugerir` passa a usá-lo; `GroqApiClient` sai). Preencher `fator_sazonalidade`
(mês ÷ média) e `fator_microgeografia` (1,00 em Canasvieiras); registrar a origem do cálculo.
Fora de Canasvieiras: aviso "sem dados de mercado para este bairro", sem calendário; a sugestão
por IA continua como hoje.

Teste retrospectivo **[C]**: comparar "repetir 2025" e o cenário provável com jan–set/2026 e mostrar
o erro na metodologia, dizendo que o cenário provável usa a tendência do próprio período (não é
validação independente).

## 6. Telas

Acesso: gestor e admin **[U]**, validado no servidor.

Página nova "Mercado" no menu **[U]**:

- **Mercado**: indicadores, sazonalidade (faturamento, ocupação, diária por ano), quartos, ranking
  de bairros, contexto FGV/Airbnb. Chart.js.
- **Previsão por imóvel**: escolher imóvel e estratégia; 12 meses × 3 cenários.
- **Simulador**: mudar diária e ocupação por mês e ver o faturamento do ano
  (diária × noites), ao lado da referência de mercado.

Página **Fontes e metodologia** **[U]**: fontes F1–F3, fórmulas, origem dos valores, limitações.
Na página Mercado há um link para ela e valores não publicados levam "≈" **[C]**.
O usuário não pediu citação junto de cada sugestão.

## 7. Alertas **[U]** (tela e sino)

- Alta temporada (jan–mar) começa em até 45 dias.
- Diária do imóvel mais de 25% acima ou abaixo da referência do mês atual para o tamanho (cenário
  provável, estratégia mercado **[C]**). Com um só preço por imóvel, é esperado que o aviso apareça
  quando a temporada muda.

Rotina diária; no máximo um aviso por gestor, tipo, imóvel e mês de referência **[C]**.

## 8. Assistente de mercado no SmartChat **[U]**

- Item fixado no topo da lista, só para gestor; motor e tabelas próprios, sem alterar as tabelas
  de conversa.
- Histórico guardado, cifrado em repouso (padrão do `CifraCampo`); botão para limpar **[C]**;
  incluído no fluxo e nos textos de exclusão de dados.
- Vai para a Groq **[U]**: pergunta (e-mails e telefones mascarados), dados de mercado e atributos
  dos imóveis do gestor. Nunca nomes, endereço, hóspedes, receita. Aviso na tela; pendência
  jurídica registrada. As perguntas anteriores usadas como contexto seguem a mesma regra **[C]**.
- Responde só com base nos dados, diz quando não sabe, marca a resposta como gerada por IA.
  Resposta é texto puro (sem HTML). Limite **[C]**: 10 por minuto e 100 por dia por gestor.
- Sem chave ou com falha: respostas prontas montadas pelo sistema para as perguntas comuns.
- Gestor suspenso ou restrito no chat não usa o assistente **[C]**.

## 9. Demonstração **[U]**

Substituir os 8 imóveis por cerca de 10 em Canasvieiras (studio a 3+), claramente fictícios, com
preços próximos às referências. Reservas fictícias de dez/2025 a mar/2027 seguindo a ocupação
mensal, para o Dashboard. Ajustar `dados-telemetria-demo.sql`, `dados-moderacao-demo.py` e o que
depender dos imóveis atuais. Continua fora de `db/migration`.

## 10. Entrega em 3 fases **[U]**

Cada fase termina com `mvn -B test`, verificação no navegador e validação do usuário.

1. Dados (V23), motor, integração com a sugestão, página Mercado (abas Mercado e Previsão),
   metodologia, demonstração.
2. Simulador, alertas e sino, assistente.
3. README, ADR-011, `STATUS_PROJETO.md`, 6 PDFs de `docs/relatorios-fonte/` e pitch, com
   referências formais. O usuário configura `GROQ_API_KEY` para validar o caminho com IA.

Testes mínimos: fórmulas com valores exatos; soma dos meses de 2025 = R$ 52.238 (±5); cenários
ordenados; IA fora da faixa, indisponível e sem chave; acesso negado a cliente; assistente sem
dado pessoal no que é enviado; alerta sem repetição.

Padrões do projeto: pacote `br.com.unisenai.smartrent`, records como DTO, injeção por construtor,
`RestClient`, front em JavaScript puro, Flyway. Respeitar os testes de inventário de rotas.

## 11. Fica a cargo de quem implementa

Nomes de tabelas, classes e rotas; layout dentro do padrão visual atual; textos de interface;
organização dos testes.
