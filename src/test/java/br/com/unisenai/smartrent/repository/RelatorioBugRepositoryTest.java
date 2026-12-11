package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.dto.AdminDtos.Pagina;
import br.com.unisenai.smartrent.dto.BugDtos.BugAdmin;
import br.com.unisenai.smartrent.dto.BugDtos.ResumoBugs;
import br.com.unisenai.smartrent.dto.BugDtos.TratarBugRequest;
import br.com.unisenai.smartrent.model.RelatorioBug;
import br.com.unisenai.smartrent.model.enums.CategoriaBug;
import br.com.unisenai.smartrent.model.enums.Dispositivo;
import br.com.unisenai.smartrent.model.enums.OrigemBug;
import br.com.unisenai.smartrent.service.BugService;
import br.com.unisenai.smartrent.service.LimitadorDeTaxa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

/** Filtros, ordem e totais da triagem rodam no banco (H2 aqui, PostgreSQL em producao). */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:relatoriosbug;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
class RelatorioBugRepositoryTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T15:00:00Z");

    @Autowired
    private RelatorioBugRepository repository;
    @Autowired
    private RelatorioBugCapturaRepository capturas;
    private BugService service;

    @BeforeEach
    void preparar() {
        repository.deleteAll();
        Clock relogio = Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo"));
        capturas.deleteAll();
        service = new BugService(repository, capturas, new LimitadorDeTaxa(relogio), relogio);
    }

    private RelatorioBug salvar(String texto, CategoriaBug cat, OrigemBug origem, String pagina) {
        return repository.save(new RelatorioBug(null, "VISITANTE", cat, origem, texto, pagina, Dispositivo.MOBILE, "390x844", "UA", AGORA));
    }

    @Test
    @DisplayName("CT1303 - Lista do admin: mais novo primeiro, filtra por situacao, tipo e texto (com % e _ tratados como texto) e pagina")
    void filtros() {
        salvar("Botao de reservar nao responde", CategoriaBug.FUNCIONAL, OrigemBug.SHAKE, "/imovel.html");
        salvar("Imagem cortada no catalogo", CategoriaBug.VISUAL, OrigemBug.MENU, "/imoveis.html");
        RelatorioBug terceiro = salvar("Calendario lento 100% das vezes", CategoriaBug.DESEMPENHO, OrigemBug.MENU, "/reservas.html");
        service.tratar(terceiro.getId(), new TratarBugRequest("RESOLVIDO", null), null);

        Pagina<BugAdmin> todos = service.listar(null, null, null, null, null);
        assertEquals(3, todos.total());
        assertEquals("Calendario lento 100% das vezes", todos.itens().get(0).descricao(), "id maior primeiro");

        assertEquals(1, service.listar(null, "RESOLVIDO", null, 0, 10).total());
        assertEquals(2, service.listar(null, "NOVO", null, 0, 10).total());
        assertEquals(1, service.listar(null, null, "VISUAL", 0, 10).total());
        assertEquals(1, service.listar("RESERVAR", null, null, 0, 10).total(), "busca sem diferenciar maiusculas");
        assertEquals(1, service.listar("/imoveis.html", null, null, 0, 10).total(), "busca tambem na pagina");
        assertEquals(1, service.listar("100%", null, null, 0, 10).total(), "% e texto, nao curinga");
        assertEquals(0, service.listar("%", "NOVO", null, 0, 10).total());
        assertEquals(2, service.listar(null, null, null, 0, 2).itens().size());
        assertEquals(2, service.listar(null, null, null, 0, 2).totalPaginas());
    }

    @Test
    @DisplayName("CT1309 - Lista do admin marca quais relatos tem captura sem carregar os bytes; bytes lidos so pelo endpoint proprio")
    void marcaCaptura() {
        RelatorioBug com = salvar("Relato com captura de tela", CategoriaBug.VISUAL, OrigemBug.SHAKE, "/");
        salvar("Relato sem captura de tela", CategoriaBug.VISUAL, OrigemBug.MENU, "/");
        capturas.save(new br.com.unisenai.smartrent.model.RelatorioBugCaptura(com.getId(), new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2}, 10, 20, AGORA));
        Pagina<BugAdmin> p = service.listar(null, null, null, 0, 10);
        assertEquals(2, p.itens().size());
        assertEquals(1, p.itens().stream().filter(BugAdmin::temCaptura).count());
        assertTrue(p.itens().stream().filter(BugAdmin::temCaptura).allMatch(b -> b.id().equals(com.getId())));
        assertEquals(4, service.captura(com.getId()).length);
        assertThrows(br.com.unisenai.smartrent.service.erro.RecursoNaoEncontradoException.class, () -> service.captura(999L));
    }

    @Test
    @DisplayName("CT1304 - Resumo: totais por situacao e quantos relatos vieram do gesto de sacudir")
    void resumo() {
        salvar("Primeiro relato de teste", CategoriaBug.OUTRO, OrigemBug.SHAKE, "/");
        salvar("Segundo relato de teste", CategoriaBug.OUTRO, OrigemBug.SHAKE, "/");
        RelatorioBug b = salvar("Terceiro relato de teste", CategoriaBug.OUTRO, OrigemBug.MENU, "/");
        service.tratar(b.getId(), new TratarBugRequest("DESCARTADO", "duplicado"), null);
        ResumoBugs r = service.resumo();
        assertEquals(2, r.novos());
        assertEquals(0, r.emAnalise());
        assertEquals(1, r.descartados());
        assertEquals(3, r.total());
        assertEquals(2, r.viaShake());
    }
}
