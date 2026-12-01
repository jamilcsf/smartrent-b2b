package br.com.unisenai.smartrent.service.mercado;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Diaria de referencia de um imovel num mes: cenario provavel ja com a estrategia, antes de qualquer ajuste
 * por caracteristicas. {@code tipoAproximado} avisa que o tipo do imovel nao esta na amostra da fonte.
 */
public record ReferenciaPreco(
        YearMonth mes,
        Estrategia estrategia,
        BigDecimal valor,
        BigDecimal fatorSazonalidade,
        GrupoQuartos grupo,
        boolean tipoAproximado) {
}
