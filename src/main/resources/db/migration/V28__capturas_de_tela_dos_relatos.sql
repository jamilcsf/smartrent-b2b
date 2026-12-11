-- =====================================================================
-- Captura de tela opcional anexada a um relato de problema (ADR-011).
--  * Tabela separada: a lista do painel nunca carrega os bytes da imagem.
--  * O servidor so grava JPEG recodificado (sem metadados), com limite de bytes e de pixels.
--  * So o ADMIN le a imagem (GET /api/admin/bugs/{id}/captura).
-- =====================================================================

create table relatorios_bug_capturas (
    id bigint primary key references relatorios_bug (id) on delete cascade,
    conteudo bytea not null,
    largura integer not null,
    altura integer not null,
    tamanho integer not null,
    criado_em timestamptz not null
);
