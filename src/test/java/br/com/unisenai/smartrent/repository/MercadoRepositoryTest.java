package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Os dados de mercado sao a propria migration: o teste executa o arquivo SQL e confere contra o relatorio. */
public class MercadoRepositoryTest {

    private static MercadoRepository repositorio;

    private static DriverManagerDataSource banco(String nome) {
        return new DriverManagerDataSource("jdbc:h2:mem:" + nome + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
    }

    /** H2 em memoria com a V23 aplicada; reutilizado pelos testes de servico. */
    public static DriverManagerDataSource bancoComDados(String nome) throws Exception {
        DriverManagerDataSource ds = banco(nome);
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new EncodedResource(new FileSystemResource(
                    "src/main/resources/db/migration/V23__mercado_canasvieiras.sql"), StandardCharsets.UTF_8));
        }
        return ds;
    }

    @BeforeAll
    static void carregar() throws Exception {
        repositorio = new MercadoRepository(JdbcClient.create(bancoComDados("mercado")));
    }

    private static void igual(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), () -> esperado + " != " + real);
    }

    @Test
    @DisplayName("CT1200 - A soma dos 12 meses de 2025 bate com o faturamento anual publicado (R$ 52.238)")
    void somaDosMesesBateComOAno() {
        DadosMercado d = repositorio.carregar().orElseThrow();
        BigDecimal soma = d.meses().values().stream().map(DadosMercado.MesBase::faturamento)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertTrue(soma.subtract(new BigDecimal("52238")).abs().compareTo(new BigDecimal("5")) <= 0, soma.toString());
        assertEquals(12, d.meses().size());
        igual("52238", d.anual().faturamento());
        igual("466", d.anual().diaria());
    }

    @Test
    @DisplayName("CT1201 - Serie mensal: 12 meses de 2023, 12 de 2025 e jan-set de 2026, com a origem de cada valor")
    void serieMensal() {
        var serie = repositorio.serie();
        assertEquals(33, serie.size());
        var jan25 = serie.stream().filter(l -> l.ano() == 2025 && l.mes() == 1).findFirst().orElseThrow();
        igual("696", jan25.diaria());
        assertEquals("PUBLICADO", jan25.origemDiaria());
        var fev25 = serie.stream().filter(l -> l.ano() == 2025 && l.mes() == 2).findFirst().orElseThrow();
        assertEquals("LIDO_DO_GRAFICO", fev25.origemDiaria());
        var set26 = serie.stream().filter(l -> l.ano() == 2026 && l.mes() == 9).findFirst().orElseThrow();
        igual("48.1", set26.ocupacao());
        igual("1950", set26.faturamento());
        var jan23 = serie.stream().filter(l -> l.ano() == 2023 && l.mes() == 1).findFirst().orElseThrow();
        assertNull(jan23.faturamento(), "o relatorio nao imprime o faturamento mensal de 2023");
    }

    @Test
    @DisplayName("CT1202 - Quartos, tendencia, ranking, fontes e contexto batem com o relatorio")
    void recortes() {
        DadosMercado d = repositorio.carregar().orElseThrow();
        assertEquals(955, d.quartos().values().stream().mapToInt(DadosMercado.Recorte::anuncios).sum());
        igual("926", d.quartos().get(GrupoQuartos.TRES_OU_MAIS).diaria());
        igual("8.2", d.tendencia().diariaPct());
        igual("-6.8", d.tendencia().ocupacaoPp());
        igual("-3.1", d.tendencia().faturamentoPct());
        var bairros = repositorio.bairros();
        assertEquals(20, bairros.size());
        assertEquals("Canasvieiras", bairros.get(9).nome());
        assertEquals(3, repositorio.fontes().size());
        assertEquals(3, repositorio.anuais().size());
        assertTrue(repositorio.indicadores().stream().anyMatch(i -> i.valor().equals("R$ 5,05 bilhões")));
    }

    @Test
    @DisplayName("CT1203 - Tabelas vazias: sem dados de mercado, sem erro")
    void semDados() throws Exception {
        DriverManagerDataSource ds = bancoComDados("mercado_vazio");
        JdbcClient jdbc = JdbcClient.create(ds);
        for (String t : new String[]{"mercado_mensal", "mercado_anual", "mercado_quartos", "mercado_variacoes"}) {
            jdbc.sql("delete from " + t).update();
        }
        assertTrue(new MercadoRepository(jdbc).carregar().isEmpty());
        assertEquals(Map.of().size(), new MercadoRepository(jdbc).serie().size());
    }
}
