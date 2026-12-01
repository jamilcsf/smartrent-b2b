package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.RelogioFalso;
import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.model.enums.TipoImovel;
import br.com.unisenai.smartrent.repository.ImovelRepository;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.repository.MercadoRepositoryTest;
import br.com.unisenai.smartrent.service.erro.AcessoNegadoException;
import br.com.unisenai.smartrent.service.erro.AcessoOcultoException;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Painel e previsao sobre os dados reais da migration, com o controle de posse do imovel. */
class MercadoServiceTest {

    private static MercadoRepository dados;

    private final ImovelRepository imoveis = mock(ImovelRepository.class);

    @BeforeAll
    static void carregar() throws Exception {
        dados = new MercadoRepository(JdbcClient.create(MercadoRepositoryTest.bancoComDados("mercado_servico")));
    }

    private MercadoService servico() {
        return new MercadoService(dados, new MotorPrevisao(), new ImovelAcesso(imoveis),
                new RelogioFalso(LocalDateTime.of(2026, 12, 1, 12, 0)));
    }

    private static Usuario usuario(long id, PapelUsuario papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setPapel(papel);
        return u;
    }

    private Imovel imovel(long id, Usuario dono, String bairro) {
        Imovel i = new Imovel();
        i.setId(id);
        i.setUsuario(dono);
        i.setTitulo("Imovel " + id);
        i.setTipoImovel(TipoImovel.APARTAMENTO);
        i.setNumeroQuartos(2);
        i.setValorDiariaBase(new BigDecimal("400.00"));
        Endereco e = new Endereco();
        e.setBairro(bairro);
        e.setCidade("Florianopolis");
        e.setEstado("SC");
        i.setEndereco(e);
        when(imoveis.findById(id)).thenReturn(Optional.of(i));
        return i;
    }

    @Test
    @DisplayName("CT1233 - Painel traz as series, o ranking, as fontes e o teste retrospectivo de jan-set/2026")
    void painel() {
        var p = servico().painel(usuario(1, PapelUsuario.ANFITRIAO));

        assertEquals(33, p.serie().size());
        assertEquals(20, p.bairros().size());
        assertEquals(3, p.fontes().size());
        var r = p.retrospectivo();
        assertEquals(9, r.meses());
        // Valores conferidos a parte, a partir das duas series mensais.
        assertEquals(new BigDecimal("7.49"), r.repetirAnoAnterior().diariaPct());
        assertEquals(new BigDecimal("6.90"), r.repetirAnoAnterior().ocupacaoPp());
        assertEquals(new BigDecimal("7.65"), r.cenarioProvavel().diariaPct());
        assertEquals(new BigDecimal("2.57"), r.cenarioProvavel().ocupacaoPp());
    }

    @Test
    @DisplayName("CT1234 - Previsao: 12 meses a partir do mes atual, com totais por cenario")
    void previsao() {
        Usuario g = usuario(1, PapelUsuario.ANFITRIAO);
        imovel(7, g, "Canasvieiras");

        var p = servico().previsao(g, 7L, Estrategia.MERCADO);

        assertTrue(p.disponivel());
        assertEquals(12, p.meses().size());
        assertEquals("2026-12", p.meses().get(0).mes());
        assertEquals("2027-11", p.meses().get(11).mes());
        assertEquals(new BigDecimal("791.62"), p.meses().get(0).provavel().diaria());
        assertEquals("2 quartos", p.grupo());
        BigDecimal soma = p.meses().stream().map(m -> m.provavel().faturamento()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(soma, p.faturamentoTotal().provavel());
        assertTrue(p.faturamentoTotal().conservador().compareTo(soma) < 0);
        assertTrue(p.faturamentoTotal().otimista().compareTo(soma) > 0);
    }

    @Test
    @DisplayName("CT1235 - Fora de Canasvieiras a previsao fica indisponivel, com o motivo, sem numeros")
    void foraDaCobertura() {
        Usuario g = usuario(1, PapelUsuario.ANFITRIAO);
        imovel(8, g, "Ingleses");

        var p = servico().previsao(g, 8L, Estrategia.MERCADO);

        assertFalse(p.disponivel());
        assertEquals(MercadoService.SEM_COBERTURA, p.motivo());
        assertTrue(p.meses().isEmpty());
        assertNull(p.faturamentoTotal());
    }

    @Test
    @DisplayName("CT1236 - Cliente nao ve o painel e gestor nao ve a previsao de imovel alheio; admin ve")
    void posse() {
        Usuario dono = usuario(1, PapelUsuario.ANFITRIAO);
        imovel(9, dono, "Canasvieiras");

        assertThrows(AcessoNegadoException.class, () -> servico().painel(usuario(2, PapelUsuario.CLIENTE)));
        assertThrows(AcessoOcultoException.class,
                () -> servico().previsao(usuario(3, PapelUsuario.ANFITRIAO), 9L, Estrategia.MERCADO));
        assertTrue(servico().previsao(usuario(4, PapelUsuario.ADMIN), 9L, Estrategia.MERCADO).disponivel());
    }
}
