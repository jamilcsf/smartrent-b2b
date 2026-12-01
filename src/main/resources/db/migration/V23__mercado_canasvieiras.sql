-- =====================================================================
-- Dados de mercado de Canasvieiras (Florianopolis/SC): referencia para a previsao de preco.
--
-- Fonte principal: Seazone, "Relatorio Panorama - Canasvieiras" (anuncios publicos do Airbnb coletados pela
-- Seazone), jan/2023 a set/2026, atualizado em 20/10/2026, consultado em 30/11/2026. Contexto: estudo da FGV a
-- pedido do Airbnb (edicao 2026). Sao numeros de MERCADO, nao estimativa nem promessa para um imovel.
--
-- Origem de cada valor (colunas origem_*):
--   PUBLICADO        impresso no relatorio;
--   LIDO_DO_GRAFICO  calculado pela posicao do ponto no grafico vetorial do PDF, calibrada pelos rotulos impressos
--                    (erro de cerca de 0,5 p.p. e de poucos reais em 2025/2026; maior nas linhas tracejadas de 2023).
--
-- Atualizar os dados = NOVA migration; nunca editar esta. 2024 nao tem serie mensal (coleta parcial em fevereiro).
-- Teste: MercadoRepositoryTest executa este arquivo em H2.
-- =====================================================================

create table mercado_fontes (
    id varchar(30) primary key,
    titulo varchar(200) not null,
    autor varchar(120) not null,
    url varchar(300) not null,
    periodo varchar(120) not null,
    atualizado_em date,
    consultado_em date not null,
    ressalva varchar(600) not null
);

create table mercado_mensal (
    bairro varchar(60) not null,
    ano int not null,
    mes int not null check (mes between 1 and 12),
    faturamento numeric(10,2),
    origem_faturamento varchar(20) check (origem_faturamento in ('PUBLICADO','LIDO_DO_GRAFICO','DERIVADO')),
    ocupacao numeric(5,2),
    origem_ocupacao varchar(20) check (origem_ocupacao in ('PUBLICADO','LIDO_DO_GRAFICO','DERIVADO')),
    diaria numeric(10,2),
    origem_diaria varchar(20) check (origem_diaria in ('PUBLICADO','LIDO_DO_GRAFICO','DERIVADO')),
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (bairro, ano, mes)
);

-- Resumo anual (parcial = periodo ainda aberto: 2026 vai de janeiro a setembro).
create table mercado_anual (
    bairro varchar(60) not null,
    ano int not null,
    parcial boolean not null,
    ocupacao numeric(5,2) not null,
    diaria numeric(10,2) not null,
    faturamento numeric(12,2) not null,
    anuncios int not null,
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (bairro, ano)
);

create table mercado_quartos (
    bairro varchar(60) not null,
    ano int not null,
    grupo varchar(20) not null check (grupo in ('STUDIO_1','DOIS','TRES_OU_MAIS')),
    ocupacao numeric(5,2) not null,
    diaria numeric(10,2) not null,
    faturamento_anual numeric(12,2) not null,
    faturamento_mensal numeric(10,2) not null,
    anuncios int not null,
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (bairro, ano, grupo)
);

-- Variacao contra o ano anterior, comparando os mesmos anuncios nos mesmos meses.
create table mercado_variacoes (
    bairro varchar(60) not null,
    ano int not null,
    comparacao varchar(60) not null,
    faturamento_pct numeric(6,2) not null,
    ocupacao_pp numeric(6,2) not null,
    diaria_pct numeric(6,2) not null,
    anuncios int not null,
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (bairro, ano)
);

-- Ranking de bairros de Florianopolis em 2025 (so contexto; o relatorio consultado mostra 20 dos 23).
create table mercado_bairros (
    ano int not null,
    posicao int not null,
    nome varchar(60) not null,
    faturamento numeric(12,2) not null,
    ocupacao numeric(5,2) not null,
    diaria numeric(10,2) not null,
    anuncios int not null,
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (ano, posicao)
);

-- Indicadores avulsos, ja formatados, para exibicao.
create table mercado_indicadores (
    grupo varchar(30) not null,
    ordem int not null,
    rotulo varchar(120) not null,
    valor varchar(60) not null,
    fonte_id varchar(30) not null references mercado_fontes (id),
    primary key (grupo, ordem)
);

insert into mercado_fontes (id, titulo, autor, url, periodo, atualizado_em, consultado_em, ressalva) values
 ('SEAZONE_PANORAMA', 'Relatório Panorama — Canasvieiras', 'Seazone',
  'https://seazone.com.br/lps/panorama/relatorio/sc/florianopolis/canasvieiras', 'jan/2023 a set/2026',
  date '2026-10-20', date '2026-11-30',
  'Anúncios públicos do Airbnb (apartamentos e casas inteiros) coletados pela Seazone; não é publicação do Airbnb. Reservas do Booking e diretas ficam de fora. Diária sem taxa de limpeza e antes da comissão. Números de mercado, não estimativa nem promessa para um imóvel específico.'),
 ('FGV_AIRBNB_2026', 'Impactos e benefícios econômicos do Airbnb no Brasil, edição 2026', 'Fundação Getulio Vargas (FGV), a pedido do Airbnb',
  'https://projetos.fgv.br/sites/default/files/2026-09/relatorio-airbnb-fgv-2026-dados-2025_v11.pdf', '2025',
  null, date '2026-11-30',
  'Pesquisa de insumo-produto sobre o município de Florianópolis, p. 19. Não há recorte de Canasvieiras. Usada só como contexto; não entra no cálculo de preço.'),
 ('AIRBNB_NEWSROOM_2026', 'Em Florianópolis, impacto econômico do Airbnb chega a R$ 5 bilhões, indica FGV', 'Airbnb Newsroom',
  'https://news.airbnb.com/br/em-florianopolis-impacto-economico-do-airbnb-chega-a-r-5-bilhoes-indica-fgv', '2025',
  date '2026-08-26', date '2026-11-30',
  'Divulgação do Airbnb sobre o estudo da FGV. Só contexto.');

-- 2025: faturamento impresso mes a mes.
insert into mercado_mensal (bairro, ano, mes, faturamento, origem_faturamento, ocupacao, origem_ocupacao, diaria, origem_diaria, fonte_id) values
 ('Canasvieiras', 2025,  1, 12340, 'PUBLICADO', 93.2, 'PUBLICADO',       696, 'PUBLICADO',       'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  2,  9132, 'PUBLICADO', 87.1, 'LIDO_DO_GRAFICO', 581, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  3,  5226, 'PUBLICADO', 74.3, 'LIDO_DO_GRAFICO', 432, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  4,  3547, 'PUBLICADO', 59.9, 'LIDO_DO_GRAFICO', 338, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  5,  1968, 'PUBLICADO', 49.7, 'LIDO_DO_GRAFICO', 262, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  6,  1616, 'PUBLICADO', 42.4, 'LIDO_DO_GRAFICO', 246, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  7,  1955, 'PUBLICADO', 52.0, 'LIDO_DO_GRAFICO', 218, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  8,  1590, 'PUBLICADO', 44.8, 'LIDO_DO_GRAFICO', 200, 'PUBLICADO',       'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025,  9,  2478, 'PUBLICADO', 57.1, 'LIDO_DO_GRAFICO', 233, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, 10,  2725, 'PUBLICADO', 56.7, 'LIDO_DO_GRAFICO', 247, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, 11,  3140, 'PUBLICADO', 56.4, 'LIDO_DO_GRAFICO', 325, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, 12,  6520, 'PUBLICADO', 61.8, 'LIDO_DO_GRAFICO', 611, 'PUBLICADO',       'SEAZONE_PANORAMA');

-- 2023 e 2026: o relatorio nao imprime o faturamento mensal (exceto set/2026).
insert into mercado_mensal (bairro, ano, mes, ocupacao, origem_ocupacao, diaria, origem_diaria, fonte_id) values
 ('Canasvieiras', 2023,  1, 86.8, 'LIDO_DO_GRAFICO', 512, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  2, 78.7, 'LIDO_DO_GRAFICO', 429, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  3, 62.6, 'LIDO_DO_GRAFICO', 289, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  4, 53.0, 'LIDO_DO_GRAFICO', 252, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  5, 42.7, 'LIDO_DO_GRAFICO', 203, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  6, 38.2, 'LIDO_DO_GRAFICO', 174, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  7, 48.6, 'LIDO_DO_GRAFICO', 182, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  8, 49.6, 'LIDO_DO_GRAFICO', 169, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023,  9, 51.2, 'LIDO_DO_GRAFICO', 198, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023, 10, 53.0, 'LIDO_DO_GRAFICO', 206, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023, 11, 59.7, 'LIDO_DO_GRAFICO', 263, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2023, 12, 57.1, 'LIDO_DO_GRAFICO', 508, 'PUBLICADO',       'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  1, 84.2, 'LIDO_DO_GRAFICO', 769, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  2, 78.6, 'LIDO_DO_GRAFICO', 620, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  3, 73.0, 'LIDO_DO_GRAFICO', 408, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  4, 52.0, 'LIDO_DO_GRAFICO', 308, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  5, 40.4, 'LIDO_DO_GRAFICO', 256, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  6, 37.7, 'LIDO_DO_GRAFICO', 240, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  7, 42.9, 'LIDO_DO_GRAFICO', 250, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  8, 41.5, 'LIDO_DO_GRAFICO', 215, 'LIDO_DO_GRAFICO', 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026,  9, 48.1, 'PUBLICADO',       263, 'PUBLICADO',       'SEAZONE_PANORAMA');

update mercado_mensal set faturamento = 1950, origem_faturamento = 'PUBLICADO'
 where bairro = 'Canasvieiras' and ano = 2026 and mes = 9;

insert into mercado_anual (bairro, ano, parcial, ocupacao, diaria, faturamento, anuncios, fonte_id) values
 ('Canasvieiras', 2023, false, 62.8, 368, 33785, 739, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, false, 69.8, 466, 52238, 955, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026, true,  64.0, 496, 38639, 861, 'SEAZONE_PANORAMA');

insert into mercado_quartos (bairro, ano, grupo, ocupacao, diaria, faturamento_anual, faturamento_mensal, anuncios, fonte_id) values
 ('Canasvieiras', 2025, 'STUDIO_1',     69.4, 346, 44616, 3718, 516, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, 'DOIS',         72.0, 558, 62288, 5191, 333, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, 'TRES_OU_MAIS', 64.3, 926, 83530, 6961, 106, 'SEAZONE_PANORAMA');

insert into mercado_variacoes (bairro, ano, comparacao, faturamento_pct, ocupacao_pp, diaria_pct, anuncios, fonte_id) values
 ('Canasvieiras', 2024, '2024 vs 2023 (sem fevereiro)', 28.8,  2.8, 15.5, 406, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2025, '2025 vs 2024 (sem fevereiro)', 23.9,  3.6, 20.2, 478, 'SEAZONE_PANORAMA'),
 ('Canasvieiras', 2026, '2026 vs 2025 (jan–set)',       -3.1, -6.8,  8.2, 484, 'SEAZONE_PANORAMA');

insert into mercado_bairros (ano, posicao, nome, faturamento, ocupacao, diaria, anuncios, fonte_id) values
 (2025,  1, 'Jurerê Internacional',      87963, 60.6, 992,  272, 'SEAZONE_PANORAMA'),
 (2025,  2, 'Jurerê',                    71549, 65.0, 647,  458, 'SEAZONE_PANORAMA'),
 (2025,  3, 'Agronômica',                66267, 66.8, 372,   77, 'SEAZONE_PANORAMA'),
 (2025,  4, 'Rio Tavares',               59430, 69.2, 537,  420, 'SEAZONE_PANORAMA'),
 (2025,  5, 'Centro',                    57624, 68.3, 354,  569, 'SEAZONE_PANORAMA'),
 (2025,  6, 'Morro das Pedras',          57604, 67.7, 625,   77, 'SEAZONE_PANORAMA'),
 (2025,  7, 'Ingleses do Rio Vermelho',  55481, 68.4, 554, 1899, 'SEAZONE_PANORAMA'),
 (2025,  8, 'Ribeirão da Ilha',          54491, 60.8, 585,  149, 'SEAZONE_PANORAMA'),
 (2025,  9, 'Campeche',                  54289, 67.7, 507, 1000, 'SEAZONE_PANORAMA'),
 (2025, 10, 'Canasvieiras',              52238, 69.8, 466,  955, 'SEAZONE_PANORAMA'),
 (2025, 11, 'Córrego Grande',            52033, 71.8, 284,   70, 'SEAZONE_PANORAMA'),
 (2025, 12, 'Cachoeira do Bom Jesus',    49601, 66.9, 603,  268, 'SEAZONE_PANORAMA'),
 (2025, 13, 'Ponta das Canas',           49206, 67.7, 566,  325, 'SEAZONE_PANORAMA'),
 (2025, 14, 'Itacorubi',                 48862, 72.7, 324,  122, 'SEAZONE_PANORAMA'),
 (2025, 15, 'Lagoa da Conceição',        48299, 64.7, 392,  488, 'SEAZONE_PANORAMA'),
 (2025, 16, 'Pântano do Sul',            46899, 61.5, 581,  180, 'SEAZONE_PANORAMA'),
 (2025, 17, 'Barra da Lagoa',            44388, 69.3, 373,  258, 'SEAZONE_PANORAMA'),
 (2025, 18, 'Armação do Pântano do Sul', 43889, 62.8, 526,   89, 'SEAZONE_PANORAMA'),
 (2025, 19, 'Trindade',                  42613, 71.8, 265,  112, 'SEAZONE_PANORAMA'),
 (2025, 20, 'Carvoeira',                 41341, 72.5, 293,   46, 'SEAZONE_PANORAMA');

insert into mercado_indicadores (grupo, ordem, rotulo, valor, fonte_id) values
 ('SETEMBRO_2026', 1, 'Faturamento típico no mês', 'R$ 1.950', 'SEAZONE_PANORAMA'),
 ('SETEMBRO_2026', 2, 'Taxa de ocupação', '48,1%', 'SEAZONE_PANORAMA'),
 ('SETEMBRO_2026', 3, 'Diária média', 'R$ 263', 'SEAZONE_PANORAMA'),
 ('SETEMBRO_2026', 4, 'Anúncios ativos', '567', 'SEAZONE_PANORAMA'),
 ('SETEMBRO_2026', 5, '25% que menos faturaram: até', 'R$ 1.085', 'SEAZONE_PANORAMA'),
 ('SETEMBRO_2026', 6, '25% que mais faturaram: acima de', 'R$ 3.426', 'SEAZONE_PANORAMA'),
 ('VERAO_2025_26', 1, 'Faturamento típico na temporada', 'R$ 24.868', 'SEAZONE_PANORAMA'),
 ('VERAO_2025_26', 2, 'Variação do faturamento', '−1,2%', 'SEAZONE_PANORAMA'),
 ('VERAO_2025_26', 3, 'Taxa de ocupação', '73,4%', 'SEAZONE_PANORAMA'),
 ('VERAO_2025_26', 4, 'Diária média', 'R$ 706', 'SEAZONE_PANORAMA'),
 ('FLORIANOPOLIS_2025', 1, 'Impacto econômico total do Airbnb', 'R$ 5,05 bilhões', 'FGV_AIRBNB_2026'),
 ('FLORIANOPOLIS_2025', 2, 'Variação sobre 2024', '+7,5%', 'FGV_AIRBNB_2026'),
 ('FLORIANOPOLIS_2025', 3, 'Contribuição para o PIB', 'R$ 2,86 bilhões', 'FGV_AIRBNB_2026'),
 ('FLORIANOPOLIS_2025', 4, 'Postos de trabalho gerados ou mantidos', '31.597', 'FGV_AIRBNB_2026'),
 ('FLORIANOPOLIS_2025', 5, 'Renda', 'R$ 1,41 bilhão', 'FGV_AIRBNB_2026'),
 ('FLORIANOPOLIS_2025', 6, 'Tributos diretos', 'R$ 416,0 milhões', 'FGV_AIRBNB_2026');
