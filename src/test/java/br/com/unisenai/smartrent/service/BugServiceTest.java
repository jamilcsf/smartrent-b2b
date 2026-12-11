package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.BugDtos.BugAdmin;
import br.com.unisenai.smartrent.dto.BugDtos.NovoBugRequest;
import br.com.unisenai.smartrent.dto.BugDtos.TratarBugRequest;
import br.com.unisenai.smartrent.model.RelatorioBug;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.CategoriaBug;
import br.com.unisenai.smartrent.model.enums.Dispositivo;
import br.com.unisenai.smartrent.model.enums.OrigemBug;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.model.enums.StatusBug;
import br.com.unisenai.smartrent.repository.RelatorioBugCapturaRepository;
import br.com.unisenai.smartrent.repository.RelatorioBugRepository;
import br.com.unisenai.smartrent.model.RelatorioBugCaptura;
import br.com.unisenai.smartrent.service.erro.LimiteExcedidoException;
import br.com.unisenai.smartrent.service.erro.RecursoNaoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Relatos de problema: o envio e publico, entao toda entrada e validada e normalizada; a triagem so mexe em status e nota. */
class BugServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T15:00:00Z");
    private static final String TEXTO = "Ao tocar em Reservar a tela fica branca";

    private RelatorioBugRepository repository;
    private RelatorioBugCapturaRepository capturas;
    private BugService service;

    @BeforeEach
    void preparar() {
        repository = mock(RelatorioBugRepository.class);
        Clock relogio = Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo"));
        capturas = mock(RelatorioBugCapturaRepository.class);
        service = new BugService(repository, capturas, new LimitadorDeTaxa(relogio), relogio);
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static NovoBugRequest pedido(String texto, String categoria, String origem, String pagina, Integer l, Integer a) {
        return new NovoBugRequest(texto, categoria, origem, pagina, l, a, null);
    }

    private RelatorioBug gravado() {
        ArgumentCaptor<RelatorioBug> c = ArgumentCaptor.forClass(RelatorioBug.class);
        verify(repository).save(c.capture());
        return c.getValue();
    }

    private static Usuario usuario(long id, PapelUsuario papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNome("Ana");
        u.setEmail("ana@teste.dev");
        u.setPapel(papel);
        return u;
    }

    @Test
    @DisplayName("CT1290 - Visitante envia: grava como VISITANTE, aparelho deduzido da tela, hora do servidor e status NOVO")
    void visitanteEnvia() {
        service.registrar(pedido(TEXTO, "funcional", "shake", "/imoveis/42", 390, 844), null, "1.1.1.1", "Mozilla/5.0 (Android)");
        RelatorioBug b = gravado();
        assertNull(b.getUsuario());
        assertEquals("VISITANTE", b.getPapel());
        assertEquals(CategoriaBug.FUNCIONAL, b.getCategoria());
        assertEquals(OrigemBug.SHAKE, b.getOrigem());
        assertEquals("/imoveis/{id}", b.getPagina(), "ids numericos viram {id}");
        assertEquals(Dispositivo.MOBILE, b.getDispositivo());
        assertEquals("390x844", b.getTela());
        assertEquals(StatusBug.NOVO, b.getStatus());
        assertEquals(AGORA, b.getCriadoEm());
    }

    @Test
    @DisplayName("CT1308 - Captura: imagem valida e gravada em tabela propria (JPEG novo); invalida ou grande demais nao derruba o relato")
    void capturaOpcional() throws Exception {
        when(repository.save(any())).thenAnswer(i -> { RelatorioBug b = i.getArgument(0); return b; });
        String boa = "data:image/png;base64," + CapturaDeTelaTest.imagem("png", 360, 640, false);
        var ok = service.registrar(new NovoBugRequest(TEXTO, "VISUAL", "SHAKE", "/", 360, 640, boa), null, "7.7.7.7", null);
        assertTrue(ok.capturaAnexada());
        ArgumentCaptor<RelatorioBugCaptura> c = ArgumentCaptor.forClass(RelatorioBugCaptura.class);
        verify(capturas).save(c.capture());
        assertEquals(360, c.getValue().getLargura());
        assertEquals((byte) 0xFF, c.getValue().getConteudo()[0]);

        var sem = service.registrar(new NovoBugRequest(TEXTO, "VISUAL", "SHAKE", "/", 360, 640, "data:image/png;base64,lixo"), null, "8.8.8.8", null);
        assertFalse(sem.capturaAnexada(), "captura invalida: o relato foi gravado sem ela");
        var nenhuma = service.registrar(pedido(TEXTO, "VISUAL", "MENU", "/", 360, 640), null, "8.8.4.4", null);
        assertFalse(nenhuma.capturaAnexada());
        verify(capturas, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    @DisplayName("CT1291 - Logado: o papel vem do usuario do token, nunca do corpo")
    void logadoLevaOPapelDoToken() {
        service.registrar(pedido(TEXTO, "VISUAL", "MENU", "/perfil.html", 1280, 800), usuario(7, PapelUsuario.ANFITRIAO), "1.1.1.1", null);
        RelatorioBug b = gravado();
        assertEquals("ANFITRIAO", b.getPapel());
        assertEquals(7L, b.getUsuario().getId());
        assertEquals(Dispositivo.DESKTOP, b.getDispositivo());
        assertEquals(OrigemBug.MENU, b.getOrigem());
    }

    @Test
    @DisplayName("CT1292 - Texto: curto demais, vazio ou so espacos e recusado; controle e linhas em excesso saem; corta em 1000")
    void validaTexto() {
        for (String ruim : new String[]{null, "", "   ", "curto", "         x         "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.registrar(pedido(ruim, "VISUAL", "MENU", "/", 390, 800), null, "9.9.9.9", null), "texto: " + ruim);
        }
        verify(repository, never()).save(any());
        service.registrar(pedido("linha um\u0000\u0007\r\n\n\n\n\nlinha dois " + "x".repeat(2000), "OUTRO", "MENU", "/", 390, 800), null, "2.2.2.2", null);
        RelatorioBug b = gravado();
        assertFalse(b.getDescricao().contains("\u0000"));
        assertFalse(b.getDescricao().contains("\n\n\n"));
        assertEquals(1000, b.getDescricao().length());
    }

    @Test
    @DisplayName("CT1293 - Categoria invalida e recusada; origem desconhecida vira MENU; pagina fora do padrao e tela absurda viram nulo")
    void normaliza() {
        assertThrows(IllegalArgumentException.class,
                () -> service.registrar(pedido(TEXTO, "HACK", "MENU", "/", 390, 800), null, "3.3.3.3", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.registrar(pedido(TEXTO, null, "MENU", "/", 390, 800), null, "3.3.3.3", null));
        service.registrar(pedido(TEXTO, "OUTRO", "<script>", "/x?token=segredo#a", 99999, -1), null, "4.4.4.4", "u".repeat(500));
        RelatorioBug b = gravado();
        assertEquals(OrigemBug.MENU, b.getOrigem());
        assertNull(b.getPagina(), "query e fragmento nao entram: a pagina inteira e descartada");
        assertNull(b.getTela());
        assertEquals(200, b.getUserAgent().length(), "user-agent truncado");
    }

    @Test
    @DisplayName("CT1294 - Limite: 5 envios por IP em 10 minutos; outro IP nao e afetado; conta logada tem limite proprio por hora")
    void limites() {
        for (int i = 0; i < 5; i++) {
            service.registrar(pedido(TEXTO, "OUTRO", "MENU", "/", 390, 800), null, "5.5.5.5", null);
        }
        assertThrows(LimiteExcedidoException.class,
                () -> service.registrar(pedido(TEXTO, "OUTRO", "MENU", "/", 390, 800), null, "5.5.5.5", null));
        assertDoesNotThrow(() -> service.registrar(pedido(TEXTO, "OUTRO", "MENU", "/", 390, 800), null, "6.6.6.6", null));
        Usuario u = usuario(9, PapelUsuario.CLIENTE);
        for (int i = 0; i < 10; i++) {
            service.registrar(pedido(TEXTO, "OUTRO", "MENU", "/", 390, 800), u, "10.0.0." + i, null);
        }
        assertThrows(LimiteExcedidoException.class,
                () -> service.registrar(pedido(TEXTO, "OUTRO", "MENU", "/", 390, 800), u, "10.0.1.1", null));
    }

    @Test
    @DisplayName("CT1295 - Triagem: muda status e nota, guarda quem tratou e quando; relato inexistente e status invalido sao recusados")
    void triagem() {
        RelatorioBug b = new RelatorioBug(null, "VISITANTE", CategoriaBug.VISUAL, OrigemBug.MENU, TEXTO, "/", Dispositivo.MOBILE, null, null, AGORA.minusSeconds(60));
        when(repository.findById(5L)).thenReturn(Optional.of(b));
        Usuario admin = usuario(1, PapelUsuario.ADMIN);
        when(capturas.existsById(5L)).thenReturn(true);
        BugAdmin r = service.tratar(5L, new TratarBugRequest("em_analise", "  Reproduzi no Android  "), admin);
        assertTrue(r.temCaptura());
        assertEquals("EM_ANALISE", r.status());
        assertEquals("Reproduzi no Android", r.notaAdmin());
        assertEquals("Ana", r.tratadoPor());
        assertEquals(AGORA, b.getAtualizadoEm());
        assertEquals(TEXTO, b.getDescricao(), "a descricao original nunca muda");

        assertThrows(IllegalArgumentException.class, () -> service.tratar(5L, new TratarBugRequest("QUALQUER", null), admin));
        assertThrows(IllegalArgumentException.class, () -> service.tratar(5L, null, admin));
        when(repository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.tratar(404L, new TratarBugRequest("RESOLVIDO", null), admin));
    }
}
