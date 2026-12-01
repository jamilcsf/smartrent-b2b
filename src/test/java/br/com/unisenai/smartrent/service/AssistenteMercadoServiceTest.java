package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.RelogioFalso;
import br.com.unisenai.smartrent.config.ChatProperties;
import br.com.unisenai.smartrent.config.ChatSegurancaProperties;
import br.com.unisenai.smartrent.model.AlertaInterno;
import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.AutorAssistente;
import br.com.unisenai.smartrent.model.enums.OrigemResposta;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.model.enums.StatusAlertaInterno;
import br.com.unisenai.smartrent.model.enums.StatusAnuncio;
import br.com.unisenai.smartrent.model.enums.TipoAlertaInterno;
import br.com.unisenai.smartrent.model.enums.TipoImovel;
import br.com.unisenai.smartrent.repository.AssistenteMensagemRepository;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.security.CifraCampo;
import br.com.unisenai.smartrent.security.HmacTexto;
import br.com.unisenai.smartrent.service.assistente.AssistenteIa;
import br.com.unisenai.smartrent.service.assistente.AssistenteMercadoService;
import br.com.unisenai.smartrent.service.assistente.ContextoDoAssistente;
import br.com.unisenai.smartrent.service.assistente.RespostasDoSistema;
import br.com.unisenai.smartrent.service.erro.AcessoNegadoException;
import br.com.unisenai.smartrent.service.erro.LimiteExcedidoException;
import br.com.unisenai.smartrent.service.mercado.DadosDeTeste;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** Assistente de mercado: privacidade do que sai e do que fica gravado, contingencia sem IA, limites e posse. */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:assistente;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
@Import({AssistenteMercadoService.class, ContextoDoAssistente.class, RespostasDoSistema.class,
        MessageFilterService.class, LimitadorDeTaxa.class, AnaliseComportamentoChat.class, ImovelAcesso.class,
        TextosPoliticas.class, MotorPrevisao.class, AssistenteMercadoServiceTest.Config.class})
class AssistenteMercadoServiceTest {

    @TestConfiguration
    static class Config {
        @Bean
        RelogioFalso relogio() {
            return new RelogioFalso(LocalDateTime.of(2026, 12, 1, 12, 0));
        }

        @Bean
        ChatProperties chatProps() {
            return ChatProperties.padrao();
        }

        @Bean
        ChatSegurancaProperties chatSegurancaProps() {
            return ChatSegurancaProperties.padrao();
        }

        @Bean
        HmacTexto hmacTexto() {
            return new HmacTexto(new byte[32]);
        }

        @Bean
        CifraCampo cifraCampo() {
            return new CifraCampo(new byte[32]);
        }
    }

    @Autowired private TestEntityManager em;
    @Autowired private RelogioFalso relogio;
    @Autowired private AssistenteMercadoService assistente;
    @Autowired private AssistenteMensagemRepository mensagens;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private MercadoRepository mercado;
    @MockBean private AssistenteIa ia;

    private Usuario gestor;

    @BeforeEach
    void preparar() {
        when(mercado.carregar()).thenReturn(Optional.of(DadosDeTeste.canasvieiras()));
        when(mercado.indicadores()).thenReturn(List.of(new MercadoRepository.LinhaIndicador(
                "FLORIANOPOLIS_2025", "Impacto econômico total do Airbnb", "R$ 5,05 bilhões", "FGV_AIRBNB_2026")));
        when(ia.responder(any(), any(), any())).thenReturn("A alta temporada vai de janeiro a março.");
        relogio.avancar(Duration.ofDays(2)); // cada teste comeca fora da janela de limite do anterior
        gestor = usuario(PapelUsuario.ANFITRIAO);
    }

    private Usuario usuario(PapelUsuario papel) {
        Usuario u = new Usuario();
        u.setNome("Beatriz Sobrenome");
        u.setEmail("g" + System.nanoTime() + "@smartrent.dev");
        u.setSenhaHash("x".repeat(60));
        u.setPapel(papel);
        u.setAtivo(true);
        u.setEmailVerificadoEm(relogio.instant());
        return em.persist(u);
    }

    private void imovel(Usuario dono) {
        Imovel i = new Imovel();
        i.setUsuario(dono);
        i.setTitulo("Casa da Dona Zuleica");
        i.setDescricao("Chave com o porteiro");
        i.setTipoImovel(TipoImovel.APARTAMENTO);
        i.setCapacidadeHospedes(4);
        i.setNumeroQuartos(2);
        i.setNumeroBanheiros(1);
        i.setMetragemQuadrada(64);
        i.setValorDiariaBase(new BigDecimal("987.65"));
        i.setComodidades(List.of("Piscina", "WhatsApp 48 99999-1234"));
        i.setStatus(StatusAnuncio.PUBLICADO);
        Endereco e = new Endereco();
        e.setLogradouro("Rua Secreta");
        e.setNumero("777");
        e.setCep("88054-123");
        e.setBairro("Canasvieiras");
        e.setCidade("Florianopolis");
        e.setEstado("SC");
        i.setEndereco(e);
        em.persist(i);
        em.flush();
    }

    @Test
    @DisplayName("CT1250 - Pergunta e resposta ficam gravadas cifradas; o historico volta em ordem")
    void historicoCifrado() {
        var troca = assistente.perguntar(gestor, "Quando é a alta temporada?");

        assertEquals(AutorAssistente.GESTOR, troca.pergunta().autor());
        assertEquals(OrigemResposta.IA, troca.resposta().origem());
        em.flush();
        List<String> colunas = jdbc.queryForList("select texto from assistente_mensagens", String.class);
        assertEquals(2, colunas.size());
        assertTrue(colunas.stream().allMatch(c -> c.startsWith("v2:") && !c.contains("temporada")), colunas.toString());
        var conversa = assistente.conversa(gestor);
        assertEquals(List.of("Quando é a alta temporada?", "A alta temporada vai de janeiro a março."),
                conversa.mensagens().stream().map(m -> m.texto()).toList());
        assertNull(conversa.restricao());
        assertTrue(conversa.aviso().contains("IA"));
    }

    @Test
    @DisplayName("CT1251 - Telefone e e-mail nao sao gravados nem enviados, nem depois como historico; valores e datas ficam")
    @SuppressWarnings("unchecked")
    void mascaramento() {
        assistente.perguntar(gestor, "Ligue 48 99999-1234 ou escreva para fulano@exemplo.com. "
                + "Posso cobrar R$ 1.250,00 em 20/12/2026?");
        assistente.perguntar(gestor, "E em janeiro?");

        ArgumentCaptor<List<AssistenteIa.Turno>> historico = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> pergunta = ArgumentCaptor.forClass(String.class);
        verify(ia, times(2)).responder(any(), historico.capture(), pergunta.capture());
        String enviado = pergunta.getAllValues().get(0) + historico.getAllValues().get(1);
        assertFalse(enviado.contains("99999"), enviado);
        assertFalse(enviado.contains("fulano@"), enviado);
        assertTrue(enviado.contains("R$ 1.250,00") && enviado.contains("20/12/2026"), enviado);
        String gravado = assistente.conversa(gestor).mensagens().get(0).texto();
        assertFalse(gravado.contains("99999") || gravado.contains("fulano@"), gravado);
        assertTrue(historico.getAllValues().get(0).isEmpty());
        assertEquals(2, historico.getAllValues().get(1).size());
    }

    @Test
    @DisplayName("CT1252 - O contexto leva mercado e caracteristicas; nunca titulo, descricao, endereco, preco, nome ou contato")
    void contextoSemDadosSensiveis() {
        imovel(gestor);
        assistente.perguntar(gestor, "Que diária usar?");

        ArgumentCaptor<String> contexto = ArgumentCaptor.forClass(String.class);
        verify(ia).responder(contexto.capture(), any(), any());
        String c = contexto.getValue();
        for (String presente : List.of("Canasvieiras", "52238", "Seazone", "2 quartos", "64 m²", "Piscina",
                "R$ 5,05 bilhões", "FGV", "2027-01")) {
            assertTrue(c.contains(presente), presente + " ausente");
        }
        for (String proibido : List.of("Zuleica", "porteiro", "Rua Secreta", "777", "88054", "987", "99999",
                "Beatriz", "@smartrent")) {
            assertFalse(c.contains(proibido), proibido + " nao pode sair");
        }
    }

    @Test
    @DisplayName("CT1253 - IA indisponivel ou com resposta vazia: o sistema responde com os dados, sem erro")
    void semIa() {
        imovel(gestor);
        when(ia.responder(any(), any(), any())).thenThrow(new AssistenteIa.IaIndisponivelException("fora"));

        var temporada = assistente.perguntar(gestor, "Quando é a alta temporada?");
        assertEquals(OrigemResposta.SISTEMA, temporada.resposta().origem());
        assertTrue(temporada.resposta().texto().contains("janeiro"));
        assertTrue(temporada.resposta().texto().contains("12.340"), temporada.resposta().texto());

        var diaria = assistente.perguntar(gestor, "Que DIÁRIA devo cobrar?");
        assertTrue(diaria.resposta().texto().contains("791,62"), diaria.resposta().texto());
        assertTrue(diaria.resposta().texto().contains("dezembro/2026"));

        var outro = assistente.perguntar(gestor, "Qual a cor do céu?");
        assertTrue(outro.resposta().texto().contains("alta temporada"), "lista do que sabe responder");

        reset(ia);
        when(ia.responder(any(), any(), any())).thenReturn("   ");
        assertEquals(OrigemResposta.SISTEMA, assistente.perguntar(gestor, "E 2026?").resposta().origem());
    }

    @Test
    @DisplayName("CT1254 - Resposta da IA vira texto puro e limitado")
    void respostaTratada() {
        when(ia.responder(any(), any(), any())).thenReturn("<img src=x onerror=alert(1)>Olá " + "a".repeat(3000));

        String texto = assistente.perguntar(gestor, "oi").resposta().texto();

        assertFalse(texto.contains("<img"));
        assertTrue(texto.length() <= 1500);
    }

    @Test
    @DisplayName("CT1255 - Pergunta vazia ou longa e recusada sem gravar; 10 por minuto")
    void limites() {
        assertThrows(IllegalArgumentException.class, () -> assistente.perguntar(gestor, "   "));
        assertThrows(IllegalArgumentException.class, () -> assistente.perguntar(gestor, null));
        assertThrows(IllegalArgumentException.class, () -> assistente.perguntar(gestor, "a".repeat(501)));
        assertEquals(0, mensagens.count());

        for (int i = 0; i < 10; i++) {
            assistente.perguntar(gestor, "pergunta " + i);
        }
        assertThrows(LimiteExcedidoException.class, () -> assistente.perguntar(gestor, "mais uma"));
        assertEquals(20, mensagens.count());
        relogio.avancar(Duration.ofSeconds(61));
        assistente.perguntar(gestor, "agora pode");
    }

    @Test
    @DisplayName("CT1256 - 100 por dia")
    void limiteDiario() {
        for (int i = 0; i < 100; i++) {
            if (i % 10 == 0) {
                relogio.avancar(Duration.ofSeconds(61));
            }
            assistente.perguntar(gestor, "pergunta " + i);
        }
        relogio.avancar(Duration.ofSeconds(61));
        assertThrows(LimiteExcedidoException.class, () -> assistente.perguntar(gestor, "cento e um"));
        relogio.avancar(Duration.ofDays(1));
        assistente.perguntar(gestor, "no dia seguinte");
    }

    @Test
    @DisplayName("CT1257 - Sem e-mail verificado, suspenso ou com envio restrito nao pergunta, mas le e apaga")
    void restricoes() {
        assistente.perguntar(gestor, "antes");

        gestor.setEmailVerificadoEm(null);
        assertThrows(AcessoNegadoException.class, () -> assistente.perguntar(gestor, "x"));
        gestor.setEmailVerificadoEm(relogio.instant());

        gestor.setAtivo(false);
        assertThrows(AcessoNegadoException.class, () -> assistente.perguntar(gestor, "x"));
        gestor.setAtivo(true);

        AlertaInterno alerta = new AlertaInterno();
        alerta.setUsuario(gestor);
        alerta.setTipo(TipoAlertaInterno.ENVIO_EM_MASSA);
        alerta.setStatus(StatusAlertaInterno.ABERTO);
        alerta.setContagem(6);
        alerta.setJanelaInicio(relogio.instant());
        alerta.setJanelaFim(relogio.instant());
        alerta.setCriadoEm(relogio.instant());
        em.persistAndFlush(alerta);
        assertThrows(AcessoNegadoException.class, () -> assistente.perguntar(gestor, "x"));

        var conversa = assistente.conversa(gestor);
        assertNotNull(conversa.restricao());
        assertEquals(2, conversa.mensagens().size());
        assistente.limpar(gestor);
        assertTrue(assistente.conversa(gestor).mensagens().isEmpty());
    }

    @Test
    @DisplayName("CT1258 - Cada gestor ve e apaga so a propria conversa; cliente nao usa")
    void posse() {
        Usuario outro = usuario(PapelUsuario.ANFITRIAO);
        assistente.perguntar(gestor, "minha");
        assistente.perguntar(outro, "dele");

        assertEquals(2, assistente.conversa(gestor).mensagens().size());
        assistente.limpar(gestor);
        assertEquals(0, mensagens.countByUsuarioId(gestor.getId()));
        assertEquals(2, mensagens.countByUsuarioId(outro.getId()));

        Usuario cliente = usuario(PapelUsuario.CLIENTE);
        assertThrows(AcessoNegadoException.class, () -> assistente.perguntar(cliente, "oi"));
        assertThrows(AcessoNegadoException.class, () -> assistente.conversa(cliente));
        assertThrows(AcessoNegadoException.class, () -> assistente.limpar(cliente));
        verify(ia, times(2)).responder(any(), any(), any());
    }
}
