package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.RelogioFalso;
import br.com.unisenai.smartrent.dto.MercadoDtos.AlertaMercado;
import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.model.enums.StatusAnuncio;
import br.com.unisenai.smartrent.model.enums.TipoAlertaMercado;
import br.com.unisenai.smartrent.model.enums.TipoImovel;
import br.com.unisenai.smartrent.repository.AlertaMercadoEnviadoRepository;
import br.com.unisenai.smartrent.repository.ImovelRepository;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.repository.NotificacaoRepository;
import br.com.unisenai.smartrent.security.CifraCampo;
import br.com.unisenai.smartrent.service.erro.AcessoNegadoException;
import br.com.unisenai.smartrent.service.mercado.DadosDeTeste;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Avisos de mercado contra um banco real (H2): quando aparecem, quem recebe e que nao se repetem. Em dezembro/2026
 * a referencia de um imovel de 2 quartos e R$ 791,62.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:alertas;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
@Import({AlertaMercadoService.class, AlertaMercadoJob.class, NotificacaoService.class, MotorPrevisao.class,
        ImovelAcesso.class, AlertaMercadoServiceTest.Config.class})
class AlertaMercadoServiceTest {

    @TestConfiguration
    static class Config {
        @Bean
        RelogioFalso relogio() {
            return new RelogioFalso(LocalDateTime.of(2026, 12, 1, 12, 0));
        }

        @Bean
        CifraCampo cifraCampo() {
            return new CifraCampo(new byte[32]);
        }
    }

    @Autowired private TestEntityManager em;
    @Autowired private RelogioFalso relogio;
    @Autowired private AlertaMercadoService servico;
    @Autowired private AlertaMercadoJob job;
    @Autowired private AlertaMercadoEnviadoRepository enviados;
    @Autowired private NotificacaoRepository notificacoes;
    @Autowired private ImovelRepository imoveis;
    @MockBean private MercadoRepository mercado;

    private Usuario gestor;

    @BeforeEach
    void preparar() {
        when(mercado.carregar()).thenReturn(Optional.of(DadosDeTeste.canasvieiras()));
        // O relogio e compartilhado entre os testes: volta sempre a 01/12/2026.
        relogio.avancar(Duration.between(relogio.agora(), LocalDateTime.of(2026, 12, 1, 12, 0)));
        gestor = usuario(PapelUsuario.ANFITRIAO, true);
    }

    private Usuario usuario(PapelUsuario papel, boolean ativo) {
        Usuario u = new Usuario();
        u.setNome("Gestor");
        u.setEmail("g" + System.nanoTime() + "@smartrent.dev");
        u.setSenhaHash("x".repeat(60));
        u.setPapel(papel);
        u.setAtivo(ativo);
        return em.persist(u);
    }

    private Imovel imovel(Usuario dono, String bairro, String preco, boolean ativo) {
        Imovel i = new Imovel();
        i.setUsuario(dono);
        i.setTitulo("Apto " + bairro);
        i.setTipoImovel(TipoImovel.APARTAMENTO);
        i.setCapacidadeHospedes(4);
        i.setNumeroQuartos(2);
        i.setNumeroBanheiros(1);
        i.setValorDiariaBase(preco == null ? null : new BigDecimal(preco));
        i.setStatus(StatusAnuncio.PUBLICADO);
        i.setAtivo(ativo);
        Endereco e = new Endereco();
        e.setLogradouro("Rua A");
        e.setBairro(bairro);
        e.setCidade("Florianopolis");
        e.setEstado("SC");
        e.setCep("88054-000");
        i.setEndereco(e);
        return em.persist(i);
    }

    private List<TipoAlertaMercado> tipos() {
        return servico.listar(gestor).stream().map(AlertaMercado::tipo).toList();
    }

    @Test
    @DisplayName("CT1240 - Alta temporada: avisa de 45 a 1 dia antes de 1o de janeiro, nunca antes nem durante")
    void altaTemporada() {
        imovel(gestor, "Canasvieiras", "791.62", true);

        var aviso = servico.listar(gestor).get(0);
        assertEquals(TipoAlertaMercado.ALTA_TEMPORADA, aviso.tipo());
        assertEquals("Alta temporada em 31 dias", aviso.titulo());
        assertEquals("2027-01", aviso.mesReferencia());
        assertNull(aviso.imovelId());

        irPara(LocalDateTime.of(2026, 11, 17, 12, 0)); // 45 dias antes
        assertTrue(tipos().contains(TipoAlertaMercado.ALTA_TEMPORADA));
        irPara(LocalDateTime.of(2026, 11, 16, 12, 0)); // 46 dias antes
        assertFalse(tipos().contains(TipoAlertaMercado.ALTA_TEMPORADA));
        irPara(LocalDateTime.of(2026, 12, 31, 12, 0));
        assertEquals("Alta temporada em 1 dia", servico.listar(gestor).get(0).titulo());
        irPara(LocalDateTime.of(2027, 1, 5, 12, 0));
        assertFalse(tipos().contains(TipoAlertaMercado.ALTA_TEMPORADA));
    }

    private void irPara(LocalDateTime quando) {
        relogio.avancar(Duration.between(relogio.agora(), quando));
    }

    @Test
    @DisplayName("CT1241 - Preco: so avisa quando passa de 25% acima ou abaixo da referencia")
    void limiteDePreco() {
        irPara(LocalDateTime.of(2026, 11, 1, 12, 0)); // sem o aviso de temporada
        Imovel i = imovel(gestor, "Canasvieiras", "400.00", true);
        // Referencia de novembro, 2 quartos: 325 x 558/466 x 1,082 = 421,07.
        for (String dentro : new String[]{"421.07", "526.33", "315.81"}) {
            i.setValorDiariaBase(new BigDecimal(dentro));
            em.flush();
            assertTrue(tipos().isEmpty(), dentro);
        }
        i.setValorDiariaBase(new BigDecimal("528.86"));
        em.flush();
        var acima = servico.listar(gestor).get(0);
        assertEquals(TipoAlertaMercado.DIARIA_ACIMA, acima.tipo());
        assertTrue(acima.mensagem().contains("25,6% acima"), acima.mensagem());
        assertTrue(acima.mensagem().contains("R$ 421,07"), acima.mensagem());
        assertEquals("/mercado.html?aba=previsao&imovel=" + i.getId(), acima.link());

        i.setValorDiariaBase(new BigDecimal("313.28"));
        em.flush();
        var abaixo = servico.listar(gestor).get(0);
        assertEquals(TipoAlertaMercado.DIARIA_ABAIXO, abaixo.tipo());
        assertTrue(abaixo.mensagem().contains("25,6% abaixo"), abaixo.mensagem());
    }

    @Test
    @DisplayName("CT1242 - Imovel sem preco, de outro bairro, inativo ou de outro gestor nao gera aviso de preco")
    void semAvisoIndevido() {
        imovel(gestor, "Ingleses", "5000.00", true);
        imovel(gestor, "Canasvieiras", "5000.00", false);
        imovel(usuario(PapelUsuario.ANFITRIAO, true), "Canasvieiras", "5000.00", true);
        em.flush();
        assertTrue(tipos().isEmpty(), "sem imovel coberto nao ha nem o aviso de temporada");

        imovel(gestor, "Canasvieiras", null, true);
        em.flush();
        assertEquals(List.of(TipoAlertaMercado.ALTA_TEMPORADA), tipos());
    }

    @Test
    @DisplayName("CT1243 - O sino recebe cada aviso uma vez; no mes seguinte o aviso de preco volta")
    void semRepeticao() {
        imovel(gestor, "Canasvieiras", "2000.00", true);
        em.flush();

        job.executar();
        job.executar();

        assertEquals(2, notificacoes.countByUsuarioIdAndLidaFalse(gestor.getId()));
        assertEquals(2, enviados.count());
        assertEquals(0, servico.notificar(gestor.getId()));

        irPara(LocalDateTime.of(2027, 1, 2, 12, 0));
        assertEquals(1, servico.notificar(gestor.getId()), "novo mes de referencia: avisa o preco de novo");
        assertEquals(3, notificacoes.countByUsuarioIdAndLidaFalse(gestor.getId()));
    }

    @Test
    @DisplayName("CT1244 - Cliente e conta desativada nao recebem; cliente nao consulta")
    void quemRecebe() {
        Usuario desativado = usuario(PapelUsuario.ANFITRIAO, false);
        imovel(desativado, "Canasvieiras", "2000.00", true);
        Usuario cliente = usuario(PapelUsuario.CLIENTE, true);
        imovel(cliente, "Canasvieiras", "2000.00", true);
        em.flush();

        assertEquals(0, servico.notificar(desativado.getId()));
        assertEquals(0, servico.notificar(cliente.getId()));
        assertEquals(0, notificacoes.count());
        assertThrows(AcessoNegadoException.class, () -> servico.listar(cliente));
    }
}
