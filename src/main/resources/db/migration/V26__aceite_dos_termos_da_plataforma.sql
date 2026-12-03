-- =====================================================================
-- SmartRent B2B - Aceite dos Termos de Uso da plataforma no cadastro.
-- Registra qual versao do texto a pessoa aceitou e quando. Contas
-- anteriores a esta versao ficam com os campos nulos (nao aceitaram
-- no cadastro) e nada muda para elas.
-- =====================================================================
alter table usuarios add column termos_versao varchar(20);
alter table usuarios add column termos_aceitos_em timestamptz;
