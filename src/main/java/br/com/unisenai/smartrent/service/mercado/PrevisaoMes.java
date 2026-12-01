package br.com.unisenai.smartrent.service.mercado;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

/**
 * Previsao de um mes. {@code diariaBase} e a diaria do mercado (todos os tamanhos) no mesmo mes de 2025,
 * antes de tamanho, tendencia e estrategia.
 */
public record PrevisaoMes(YearMonth mes, BigDecimal diariaBase, Map<Cenario, Valores> cenarios) {

    /** Diaria em R$, ocupacao em % e faturamento tipico (mediana do mercado) em R$. */
    public record Valores(BigDecimal diaria, BigDecimal ocupacao, BigDecimal faturamento) {
    }
}
