package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Leitura dos dados de referencia de mercado (migration V23). Sao tabelas so de consulta, sem entidade JPA:
 * nada na aplicacao grava nelas, e atualizar os numeros significa escrever uma migration nova.
 */
@Repository
public class MercadoRepository {

    private static final String BAIRRO = "Canasvieiras";
    /** Ultimo ano completo da fonte: base da previsao. */
    public static final int ANO_BASE = 2025;
    /** Ano em curso, usado como tendencia. */
    public static final int ANO_TENDENCIA = 2026;

    private final JdbcClient jdbc;

    public MercadoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record LinhaMensal(int ano, int mes, BigDecimal faturamento, String origemFaturamento,
                              BigDecimal ocupacao, String origemOcupacao, BigDecimal diaria, String origemDiaria) {
    }

    public record LinhaAnual(int ano, boolean parcial, BigDecimal ocupacao, BigDecimal diaria,
                             BigDecimal faturamento, int anuncios) {
    }

    public record LinhaQuartos(GrupoQuartos grupo, BigDecimal ocupacao, BigDecimal diaria,
                               BigDecimal faturamentoAnual, BigDecimal faturamentoMensal, int anuncios) {
    }

    public record LinhaVariacao(int ano, String comparacao, BigDecimal faturamentoPct, BigDecimal ocupacaoPp,
                                BigDecimal diariaPct, int anuncios) {
    }

    public record LinhaBairro(int posicao, String nome, BigDecimal faturamento, BigDecimal ocupacao,
                              BigDecimal diaria, int anuncios) {
    }

    public record LinhaIndicador(String grupo, String rotulo, String valor, String fonteId) {
    }

    public record Fonte(String id, String titulo, String autor, String url, String periodo,
                        LocalDate atualizadoEm, LocalDate consultadoEm, String ressalva) {
    }

    /** Insumos do motor; vazio se qualquer parte faltar (a aplicacao segue como "sem dados de mercado"). */
    public Optional<DadosMercado> carregar() {
        Map<Integer, DadosMercado.MesBase> meses = new LinkedHashMap<>();
        for (LinhaMensal l : serie()) {
            if (l.ano() == ANO_BASE && l.faturamento() != null && l.ocupacao() != null && l.diaria() != null) {
                meses.put(l.mes(), new DadosMercado.MesBase(l.mes(), l.faturamento(), l.ocupacao(), l.diaria()));
            }
        }
        Map<GrupoQuartos, DadosMercado.Recorte> quartos = new EnumMap<>(GrupoQuartos.class);
        for (LinhaQuartos q : quartos()) {
            quartos.put(q.grupo(), new DadosMercado.Recorte(q.ocupacao(), q.diaria(), q.faturamentoAnual(), q.anuncios()));
        }
        Optional<LinhaAnual> anual = anuais().stream().filter(a -> a.ano() == ANO_BASE).findFirst();
        Optional<LinhaVariacao> tendencia = variacoes().stream().filter(v -> v.ano() == ANO_TENDENCIA).findFirst();
        if (meses.size() != 12 || quartos.size() != GrupoQuartos.values().length
                || anual.isEmpty() || tendencia.isEmpty()) {
            return Optional.empty();
        }
        LinhaAnual a = anual.get();
        LinhaVariacao v = tendencia.get();
        return Optional.of(new DadosMercado(BAIRRO, meses, quartos,
                new DadosMercado.Anual(a.ano(), a.ocupacao(), a.diaria(), a.faturamento(), a.anuncios()),
                new DadosMercado.Variacao(v.faturamentoPct(), v.ocupacaoPp(), v.diariaPct())));
    }

    public List<LinhaMensal> serie() {
        return jdbc.sql("""
                        select ano, mes, faturamento, origem_faturamento, ocupacao, origem_ocupacao, diaria, origem_diaria
                        from mercado_mensal where bairro = :bairro order by ano, mes""")
                .param("bairro", BAIRRO)
                .query((rs, n) -> new LinhaMensal(rs.getInt("ano"), rs.getInt("mes"),
                        rs.getBigDecimal("faturamento"), rs.getString("origem_faturamento"),
                        rs.getBigDecimal("ocupacao"), rs.getString("origem_ocupacao"),
                        rs.getBigDecimal("diaria"), rs.getString("origem_diaria")))
                .list();
    }

    public List<LinhaAnual> anuais() {
        return jdbc.sql("""
                        select ano, parcial, ocupacao, diaria, faturamento, anuncios
                        from mercado_anual where bairro = :bairro order by ano""")
                .param("bairro", BAIRRO)
                .query((rs, n) -> new LinhaAnual(rs.getInt("ano"), rs.getBoolean("parcial"),
                        rs.getBigDecimal("ocupacao"), rs.getBigDecimal("diaria"),
                        rs.getBigDecimal("faturamento"), rs.getInt("anuncios")))
                .list();
    }

    public List<LinhaQuartos> quartos() {
        return jdbc.sql("""
                        select grupo, ocupacao, diaria, faturamento_anual, faturamento_mensal, anuncios
                        from mercado_quartos where bairro = :bairro and ano = :ano order by diaria""")
                .param("bairro", BAIRRO).param("ano", ANO_BASE)
                .query((rs, n) -> new LinhaQuartos(GrupoQuartos.valueOf(rs.getString("grupo")),
                        rs.getBigDecimal("ocupacao"), rs.getBigDecimal("diaria"),
                        rs.getBigDecimal("faturamento_anual"), rs.getBigDecimal("faturamento_mensal"),
                        rs.getInt("anuncios")))
                .list();
    }

    public List<LinhaVariacao> variacoes() {
        return jdbc.sql("""
                        select ano, comparacao, faturamento_pct, ocupacao_pp, diaria_pct, anuncios
                        from mercado_variacoes where bairro = :bairro order by ano""")
                .param("bairro", BAIRRO)
                .query((rs, n) -> new LinhaVariacao(rs.getInt("ano"), rs.getString("comparacao"),
                        rs.getBigDecimal("faturamento_pct"), rs.getBigDecimal("ocupacao_pp"),
                        rs.getBigDecimal("diaria_pct"), rs.getInt("anuncios")))
                .list();
    }

    public List<LinhaBairro> bairros() {
        return jdbc.sql("""
                        select posicao, nome, faturamento, ocupacao, diaria, anuncios
                        from mercado_bairros where ano = :ano order by posicao""")
                .param("ano", ANO_BASE)
                .query((rs, n) -> new LinhaBairro(rs.getInt("posicao"), rs.getString("nome"),
                        rs.getBigDecimal("faturamento"), rs.getBigDecimal("ocupacao"),
                        rs.getBigDecimal("diaria"), rs.getInt("anuncios")))
                .list();
    }

    public List<LinhaIndicador> indicadores() {
        return jdbc.sql("select grupo, rotulo, valor, fonte_id from mercado_indicadores order by grupo, ordem")
                .query((rs, n) -> new LinhaIndicador(rs.getString("grupo"), rs.getString("rotulo"),
                        rs.getString("valor"), rs.getString("fonte_id")))
                .list();
    }

    public List<Fonte> fontes() {
        return jdbc.sql("""
                        select id, titulo, autor, url, periodo, atualizado_em, consultado_em, ressalva
                        from mercado_fontes order by id desc""")
                .query((rs, n) -> new Fonte(rs.getString("id"), rs.getString("titulo"), rs.getString("autor"),
                        rs.getString("url"), rs.getString("periodo"), data(rs.getDate("atualizado_em")),
                        data(rs.getDate("consultado_em")), rs.getString("ressalva")))
                .list();
    }

    private static LocalDate data(Date d) {
        return d == null ? null : d.toLocalDate();
    }
}
