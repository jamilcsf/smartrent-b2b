-- Preco calculado so com os dados de mercado (sem IA) ganha origem propria: registrar "IA" ali seria falso (RF09).

alter table sugestoes_preco drop constraint ck_sugestoes_origem_calculo;
alter table sugestoes_preco add constraint ck_sugestoes_origem_calculo
    check (origem_calculo in ('IA_GENERATIVA','MODELO_MERCADO','FALLBACK_REGRA_NEGOCIO'));

-- Nome padrao que o PostgreSQL deu ao check de coluna criado na V5.
alter table historico_preco drop constraint historico_preco_origem_check;
alter table historico_preco add constraint ck_historico_preco_origem
    check (origem in ('MANUAL','IA','MERCADO'));
