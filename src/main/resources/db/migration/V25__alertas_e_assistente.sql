-- =====================================================================
-- Fase 2 do mercado em Canasvieiras.
--  * mercado_alertas_enviados: o que ja virou notificacao, para nao repetir o aviso. No maximo um por gestor,
--    tipo, imovel e mes de referencia. imovel_id 0 = aviso do gestor (alta temporada), sem imovel.
--  * assistente_mensagens: historico do assistente de mercado, separado das tabelas do SmartChat. O texto e cifrado
--    em repouso pela aplicacao (AES-256-GCM), ja com e-mails e telefones mascarados. O gestor pode apaga-lo.
-- =====================================================================

create table mercado_alertas_enviados (
    id bigserial primary key,
    usuario_id bigint not null references usuarios (id),
    tipo varchar(30) not null check (tipo in ('ALTA_TEMPORADA','DIARIA_ABAIXO','DIARIA_ACIMA')),
    imovel_id bigint not null,
    mes_referencia varchar(7) not null,
    criado_em timestamptz not null,
    constraint uk_mercado_alerta unique (usuario_id, tipo, imovel_id, mes_referencia)
);

create table assistente_mensagens (
    id bigserial primary key,
    usuario_id bigint not null references usuarios (id),
    autor varchar(12) not null check (autor in ('GESTOR','ASSISTENTE')),
    origem varchar(10) check (origem in ('IA','SISTEMA')),
    texto text not null,
    criada_em timestamptz not null
);
create index idx_assistente_usuario on assistente_mensagens (usuario_id, id);
