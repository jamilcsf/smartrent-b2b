-- =====================================================================
-- Relatos de problema (bug) enviados pelas pessoas que usam o site (ADR-011).
--  * Qualquer pessoa pode relatar, logada ou nao: usuario_id fica nulo para visitante.
--  * Guarda so o necessario para reproduzir o problema: texto curto (sanitizado), categoria, pagina (caminho sem query),
--    classe do aparelho, tamanho da tela e o user-agent truncado. Nunca IP, nunca conteudo de formulario.
--  * A triagem (status, nota interna, quem tratou) e feita pelo admin; a descricao original nunca e alterada.
-- =====================================================================

create table relatorios_bug (
    id bigserial primary key,
    usuario_id bigint references usuarios (id),
    papel varchar(12) not null,
    categoria varchar(12) not null,
    origem varchar(8) not null,
    descricao varchar(1000) not null,
    pagina varchar(80),
    dispositivo varchar(8) not null,
    tela varchar(11),
    user_agent varchar(200),
    status varchar(12) not null,
    nota_admin varchar(500),
    tratado_por_id bigint references usuarios (id),
    criado_em timestamptz not null,
    atualizado_em timestamptz not null
);
create index idx_bugs_status on relatorios_bug (status, criado_em desc);
create index idx_bugs_criado on relatorios_bug (criado_em desc);
create index idx_bugs_usuario on relatorios_bug (usuario_id);
