-- =====================================================================
-- SmartRent B2B — dados de demonstração
--
-- Popula o banco com um anfitrião, onze imóveis em Canasvieiras (nove no ar e
-- dois em pré-publicação, para testar a sugestão de preço) e reservas que
-- seguem a sazonalidade do bairro, para a aplicação ter o que mostrar.
--
-- TUDO AQUI É FICTÍCIO: pessoas, imóveis, endereços e reservas. Só a FORMA das
-- reservas (ocupação e diária por mês) é calibrada pelas tabelas mercado_*
-- (migration V23; fonte: Seazone, anúncios públicos do Airbnb). As reservas
-- geradas não são dados de mercado e não devem ser citadas como tal.
--
-- NÃO é migration: fica fora de db/migration de propósito, para que o
-- Flyway não o aplique em ambiente real. Rode à mão, uma vez, depois que a
-- aplicação tiver subido e criado o esquema, SEMPRE indicando o banco de
-- demonstração com -d (o script APAGA usuários, imóveis e reservas):
--
--   docker exec -i smartrent-pg psql -U postgres -d smartrent_demo < scripts/dados-demonstracao.sql
--
-- É idempotente: apaga o que existir antes de inserir, então pode ser
-- executado quantas vezes for preciso, inclusive para reiniciar a demo.
-- As datas das reservas se ajustam ao dia em que o script roda.
-- =====================================================================

delete from assistente_mensagens;
delete from mercado_alertas_enviados;
delete from comunicados;
delete from moderacao_acoes;
delete from alertas_internos;
delete from smartchat_denuncias;
delete from solicitacao_exclusao_historico;
delete from solicitacoes_exclusao;
delete from troca_email;
delete from auditoria_conta;
delete from smartchat_bloqueios_usuario;
delete from smartchat_mensagens;
delete from smartchat_conversa_reservas;
delete from smartchat_conversas;
delete from pagamentos;
delete from reembolsos;
delete from bloqueios_datas;
delete from notificacoes;
delete from lembretes_edicao;
delete from auditoria_anuncio;
delete from aceites_termo;
delete from historico_preco;
delete from anuncio_rascunhos;
delete from imovel_midias;
delete from sugestoes_preco;
delete from reserva_precos_diarios;
delete from reservas;
delete from imovel_comodidades;
delete from imoveis;
delete from usuarios;

-- pg_get_serial_sequence acha a sequencia pelo nome da tabela: as tabelas
-- renomeadas na migration V2 mantiveram o nome antigo da sequencia.
select setval(pg_get_serial_sequence('usuarios', 'id'), 1, false);
select setval(pg_get_serial_sequence('imoveis', 'id'), 1, false);
select setval(pg_get_serial_sequence('reservas', 'id'), 1, false);
select setval(pg_get_serial_sequence('sugestoes_preco', 'id'), 1, false);

-- Senha de todos: "senhaSegura123" (hash BCrypt).
-- ana@smartrent.dev e gestora (ANFITRIAO); cliente@smartrent.dev e usuario comum (CLIENTE);
-- admin@smartrent.dev e o administrador (ADMIN), que acessa /admin.html (painel e mapas de calor).
insert into usuarios (ativo, data_criacao, email_verificado_em, email, nome, papel, senha_hash) values
  (true, now(), now(), 'ana@smartrent.dev', 'Ana Beatriz Rocha', 'ANFITRIAO',
   '$2a$10$IGtVQ5X8CUmd3/v6eljUGeCeD6R751CNhvx7QKtwJ6G1HkD3ICA5S'),
  (true, now(), now(), 'cliente@smartrent.dev', 'Cliente de Teste', 'CLIENTE',
   '$2a$10$IGtVQ5X8CUmd3/v6eljUGeCeD6R751CNhvx7QKtwJ6G1HkD3ICA5S'),
  (true, now(), now(), 'admin@smartrent.dev', 'Administrador da Plataforma', 'ADMIN',
   '$2a$10$IGtVQ5X8CUmd3/v6eljUGeCeD6R751CNhvx7QKtwJ6G1HkD3ICA5S');

-- Imoveis 1 a 9 publicados; 10 e 11 em pre-publicacao, ainda sem preco.
insert into imoveis
  (ativo, capacidade_hospedes, data_cadastro, bairro, cep, cidade, estado,
   latitude, logradouro, numero, longitude, numero_banheiros, numero_quartos,
   metragem_quadrada, vagas_garagem, tipo_imovel, titulo, valor_diaria_base,
   descricao, usuario_id, status, publicado_em)
values
  (true, 3, now(), 'Canasvieiras', '88054-000', 'Florianopolis', 'SC',
   -27.4280000, 'Rua das Gaivotas', '120', -48.4590000, 1, 1, 48, 1,
   'APARTAMENTO', 'Apto Gaivotas 1Q', 440.00, 'Um quarto a 300 m da praia de Canasvieiras.', 1, 'PUBLICADO', now()),

  (true, 6, now(), 'Canasvieiras', '88054-100', 'Florianopolis', 'SC',
   -27.4310000, 'Avenida das Nacoes', '880', -48.4620000, 2, 2, 82, 2,
   'CASA', 'Casa 2Q com Piscina', 820.00, 'Piscina e churrasqueira.', 1, 'PUBLICADO', now()),

  (true, 2, now(), 'Canasvieiras', '88054-200', 'Florianopolis', 'SC',
   -27.4292000, 'Rua Madre Maria Vilac', '55', -48.4575000, 1, 1, 26, 0,
   'KITNET', 'Studio Madre Vilac', 390.00, 'Compacto, a 250 m da praia.', 1, 'PUBLICADO', now()),

  (true, 2, now(), 'Canasvieiras', '88054-210', 'Florianopolis', 'SC',
   -27.4271000, 'Rua Hipolito do Vale Pereira', '310', -48.4611000, 1, 1, 34, 1,
   'LOFT', 'Loft Beira Praia', 520.00, 'Pe-direito alto, na quadra da praia.', 1, 'PUBLICADO', now()),

  (true, 4, now(), 'Canasvieiras', '88054-220', 'Florianopolis', 'SC',
   -27.4302000, 'Rua Antenor Borges', '45', -48.4598000, 1, 2, 64, 1,
   'APARTAMENTO', 'Apto 2Q Antenor', 690.00, 'Dois quartos mobiliados.', 1, 'PUBLICADO', now()),

  (true, 5, now(), 'Canasvieiras', '88054-230', 'Florianopolis', 'SC',
   -27.4265000, 'Rua das Gaivotas', '640', -48.4552000, 2, 2, 78, 2,
   'APARTAMENTO', 'Apto 2Q Vista Mar', 960.00, 'Sacada com vista para o mar.', 1, 'PUBLICADO', now()),

  (true, 8, now(), 'Canasvieiras', '88054-240', 'Florianopolis', 'SC',
   -27.4330000, 'Servidao dos Coqueiros', '77', -48.4640000, 3, 3, 145, 2,
   'CASA', 'Casa 3Q Coqueiros', 1250.00, 'Quintal, churrasqueira e tres quartos.', 1, 'PUBLICADO', now()),

  (true, 10, now(), 'Canasvieiras', '88054-250', 'Florianopolis', 'SC',
   -27.4344000, 'Rua dos Pescadores', '210', -48.4607000, 4, 4, 210, 3,
   'CASA', 'Casa 4Q da Familia', 1480.00, 'Para grupos, com piscina.', 1, 'PUBLICADO', now()),

  (true, 12, now(), 'Canasvieiras', '88054-260', 'Florianopolis', 'SC',
   -27.4288000, 'Avenida das Nacoes', '1500', -48.4660000, 5, 6, 320, 4,
   'POUSADA', 'Pousada Mar de Canas', 1650.00, 'Seis suites e area de convivio.', 1, 'PUBLICADO', now()),

  (true, 4, now(), 'Canasvieiras', '88054-270', 'Florianopolis', 'SC',
   -27.4297000, 'Rua Francisco Faustino Martins', '90', -48.4585000, 2, 2, 70, 1,
   'APARTAMENTO', 'Apto Novo 2Q Faustino', null, 'Recem-reformado, a 400 m da praia.', 1,
   'PRE_PUBLICACAO_SEM_PRECO', null),

  (true, 2, now(), 'Canasvieiras', '88054-280', 'Florianopolis', 'SC',
   -27.4279000, 'Rua Apostolo Paschoal', '33', -48.4630000, 1, 1, 30, 0,
   'KITNET', 'Studio Novo Paschoal', null, 'Studio com cozinha compacta.', 1,
   'PRE_PUBLICACAO_SEM_PRECO', null);

insert into imovel_comodidades (imovel_id, comodidade) values
  (1,'Wi-Fi'),(1,'Ar-condicionado'),
  (2,'Piscina'),(2,'Churrasqueira'),(2,'Wi-Fi'),
  (3,'Ar-condicionado'),(3,'Wi-Fi'),
  (4,'Wi-Fi'),(4,'Mobiliado'),
  (5,'Wi-Fi'),(5,'Mobiliado'),(5,'Ar-condicionado'),
  (6,'Vista para o mar'),(6,'Wi-Fi'),(6,'Churrasqueira'),
  (7,'Churrasqueira'),(7,'Wi-Fi'),(7,'Estacionamento'),
  (8,'Piscina'),(8,'Churrasqueira'),(8,'Wi-Fi'),
  (9,'Piscina'),(9,'Cafe da manha'),(9,'Estacionamento'),
  (10,'Wi-Fi'),(10,'Ar-condicionado'),(10,'Churrasqueira'),
  (11,'Wi-Fi');

-- Um bloqueio de datas de exemplo (uso proprio) para o calendario do imovel 1.
insert into bloqueios_datas (imovel_id, data_inicio, data_fim, motivo, observacao, criado_por, criado_em)
values (1, date '2026-12-24', date '2026-12-26', 'USO_PROPRIO', 'Natal em familia', 1, now());

-- Situacoes variadas feitas a mao: pendente, cancelada e a reserva do cliente de teste.
insert into reservas
  (imovel_id, hospede_nome, hospede_email, data_checkin,
   data_checkout, valor_total, status, origem, data_criacao, versao, observacoes,
   moeda, numero_diarias, preco_diaria_snapshot, taxas_snapshot, total_snapshot,
   imovel_titulo_snapshot, limite_hospedes_snapshot, cliente_id, numero_hospedes)
values
  (5, 'Juliana Alves',  'juliana@exemplo.com',  date '2026-12-20', date '2026-12-27', 5600.00, 'PENDENTE',
   'BOOKING', now(), 0, 'Aguardando confirmacao de pagamento.', 'BRL', 7, 800, 0, 5600, 'tmp', 4, null, 3),
  (3, 'Fernanda Lima',  'fernanda@exemplo.com', date '2026-11-02', date '2026-11-05', 750.00, 'CANCELADA_SEM_REEMBOLSO',
   'OUTRA_OTA', now(), 0, 'Cancelada pelo hospede.', 'BRL', 3, 250, 0, 750, 'tmp', 2, null, 2),
  -- Reserva do cliente de teste (cliente@smartrent.dev), com pagamento aprovado: ao rodar o job de
  -- reconciliacao do SmartChat (ou ao abrir a conversa pela reserva) a conversa com a gestora aparece.
  (3, 'Cliente de Teste', 'cliente@smartrent.dev', date '2027-02-10', date '2027-02-13', 1950.00, 'CONFIRMADA',
   'DIRETA', now(), 0, null, 'BRL', 3, 650, 0, 1950, 'tmp', 2, 2, 2);

-- ---------------------------------------------------------------------
-- Reservas geradas: de dezembro/2025 a marco/2027, para os imoveis no ar.
-- Cada mes mira a ocupacao do bairro naquele mes (ajustada pelo tamanho) e usa a diaria de mercado como
-- referencia. Meses futuros recebem so parte disso, como numa agenda que ainda esta enchendo.
-- ---------------------------------------------------------------------
do $$
declare
  im record;
  ref_mes date;
  proximo date;
  mes_atual date := date_trunc('month', current_date)::date;
  ocup numeric;
  diaria_mes numeric;
  ocup_grupo numeric;
  diaria_grupo numeric;
  ocup_ano numeric;
  diaria_ano numeric;
  ritmo numeric;
  dias int;
  alvo int;
  vendidas int;
  blocos int;
  folga int;
  bloco int;
  noites int;
  entrada date;
  saida date;
  preco numeric;
  nomes text[] := array['Maria Souza','Carlos Pereira','Ricardo Nunes','Paula Martins','Bruno Teixeira',
                        'Camila Duarte','Eduardo Ramos','Larissa Prado','Marcos Vidal','Renata Coelho',
                        'Diego Farias','Sofia Arantes','Gustavo Lemos','Helena Brito'];
  canais text[] := array['AIRBNB','AIRBNB','DIRETA','BOOKING'];
  n int := 0;
begin
  select ocupacao, diaria into ocup_ano, diaria_ano from mercado_anual where bairro = 'Canasvieiras' and ano = 2025;
  if ocup_ano is null then
    raise exception 'Dados de mercado ausentes: suba a aplicacao para o Flyway aplicar a migration V23.';
  end if;

  for im in select id, numero_quartos, capacidade_hospedes from imoveis where status = 'PUBLICADO' order by id loop
    select ocupacao, diaria into ocup_grupo, diaria_grupo from mercado_quartos
     where bairro = 'Canasvieiras' and ano = 2025
       and grupo = case when im.numero_quartos <= 1 then 'STUDIO_1' when im.numero_quartos = 2 then 'DOIS' else 'TRES_OU_MAIS' end;

    for ref_mes in select generate_series(date '2025-12-01', date '2027-03-01', interval '1 month')::date loop
      proximo := (ref_mes + interval '1 month')::date;
      -- Mes com dado real (jan-set/2026) usa o proprio; os demais repetem o mesmo mes de 2025.
      select m.ocupacao, m.diaria into ocup, diaria_mes from mercado_mensal m
       where m.bairro = 'Canasvieiras' and m.mes = extract(month from ref_mes)::int
         and m.ano = case when ref_mes between date '2026-01-01' and date '2026-09-01' then 2026 else 2025 end;

      -- Passado: agenda completa. Mes atual: quase. Futuro: cada mes a frente tem menos reservas.
      ritmo := case
        when ref_mes < mes_atual then 1.0
        when ref_mes = mes_atual then 0.85
        else greatest(0.12, 0.70 - 0.18 * ((extract(year from age(ref_mes, mes_atual)) * 12
                                            + extract(month from age(ref_mes, mes_atual))) - 1))
      end;
      dias := proximo - ref_mes;
      alvo := round(dias * least(100, greatest(0, ocup + ocup_grupo - ocup_ano)) / 100.0 * ritmo);
      -- Diaria do tamanho, com a alta de 2026 depois de setembro e uma diferenca fixa por imovel (0,92 a 1,08).
      preco := round(diaria_mes * diaria_grupo / diaria_ano
                     * (case when ref_mes >= date '2026-10-01' then 1.082 else 1 end)
                     * (0.92 + (im.id % 5) * 0.04));

      blocos := greatest(1, ceil(alvo / 5.0));
      folga := greatest(0, (dias - alvo) / blocos);
      entrada := ref_mes + (im.id % 2)::int;
      vendidas := 0;
      bloco := 0;
      while vendidas < alvo and entrada < proximo loop
        noites := least(3 + ((im.id + bloco) % 5)::int, alvo - vendidas, proximo - entrada);
        saida := entrada + noites;
        if not exists (select 1 from reservas r
                        where r.imovel_id = im.id and r.status in ('PENDENTE','CONFIRMADA','CONCLUIDA')
                          and r.data_checkin < saida and r.data_checkout > entrada)
           and not exists (select 1 from bloqueios_datas b
                            where b.imovel_id = im.id and b.data_inicio < saida and b.data_fim >= entrada) then
          n := n + 1;
          insert into reservas
            (imovel_id, hospede_nome, hospede_email, data_checkin, data_checkout, valor_total, status, origem,
             data_criacao, versao, moeda, numero_diarias, preco_diaria_snapshot, taxas_snapshot, total_snapshot,
             imovel_titulo_snapshot, limite_hospedes_snapshot, numero_hospedes)
          values
            (im.id, nomes[1 + n % array_length(nomes, 1)], 'hospede' || n || '@exemplo.com', entrada, saida,
             preco * noites, case when saida <= current_date then 'CONCLUIDA' else 'CONFIRMADA' end,
             canais[1 + n % array_length(canais, 1)], least(now(), entrada::timestamp - interval '20 days'), 0,
             'BRL', noites, preco, 0, preco * noites, 'tmp', im.capacidade_hospedes,
             1 + n % im.capacidade_hospedes);
          vendidas := vendidas + noites;
        end if;
        entrada := saida + folga;
        bloco := bloco + 1;
      end loop;
    end loop;
  end loop;
end $$;

-- Snapshot das reservas (dados do imovel congelados), como faz a migration V6 para reservas antigas.
update reservas r set
    imovel_titulo_snapshot = i.titulo,
    imovel_endereco_snapshot = concat_ws(', ', i.logradouro, i.numero, i.bairro, i.cidade || '/' || i.estado),
    imovel_caracteristicas_snapshot = concat_ws(' · ', i.metragem_quadrada || ' m²',
        i.numero_quartos || ' quarto(s)', i.numero_banheiros || ' banheiro(s)'),
    limite_hospedes_snapshot = i.capacidade_hospedes
from imoveis i where i.id = r.imovel_id;

insert into pagamentos (reserva_id, valor, moeda, status, chave_idempotencia, ref_gateway, criado_em)
select id, total_snapshot, 'BRL', 'APROVADO', 'demo:reserva:' || id, 'SBX-DEMO-' || id, now()
from reservas where cliente_id is not null and status = 'CONFIRMADA';

insert into reserva_precos_diarios (reserva_id, data, valor)
select r.id, d::date, r.preco_diaria_snapshot
from reservas r, generate_series(r.data_checkin, r.data_checkout - 1, interval '1 day') d;

select 'usuarios' as tabela, count(*) from usuarios
union all select 'imoveis', count(*) from imoveis
union all select 'reservas', count(*) from reservas;
