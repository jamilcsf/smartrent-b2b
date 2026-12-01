package br.com.unisenai.smartrent.service.mercado;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Insumos do motor de previsao: o ano-base completo (2025), o recorte por quartos e a tendencia do ano em
 * curso (2026 contra 2025, mesmos anuncios). Tudo vem das tabelas {@code mercado_*}.
 */
public record DadosMercado(
        String bairro,
        Map<Integer, MesBase> meses,
        Map<GrupoQuartos, Recorte> quartos,
        Anual anual,
        Variacao tendencia) {

    /** Um mes (1 a 12) do ano-base. */
    public record MesBase(int mes, BigDecimal faturamento, BigDecimal ocupacao, BigDecimal diaria) {
    }

    public record Recorte(BigDecimal ocupacao, BigDecimal diaria, BigDecimal faturamentoAnual, int anuncios) {
    }

    public record Anual(int ano, BigDecimal ocupacao, BigDecimal diaria, BigDecimal faturamento, int anuncios) {
    }

    public record Variacao(BigDecimal faturamentoPct, BigDecimal ocupacaoPp, BigDecimal diariaPct) {
    }
}
