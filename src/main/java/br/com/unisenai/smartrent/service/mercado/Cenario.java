package br.com.unisenai.smartrent.service.mercado;

/**
 * Faixa de incerteza da previsao. Todos partem do mesmo mes de 2025 e usam apenas a variacao publicada de
 * janeiro a setembro de 2026 contra o mesmo periodo de 2025.
 */
public enum Cenario {
    /** Diaria de 2025 e a queda de ocupacao de 2026. */
    CONSERVADOR("Conservador"),
    /** Diaria e ocupacao com a tendencia de 2026; faturamento com a variacao publicada. */
    PROVAVEL("Provável"),
    /** Diaria com a alta de 2026 e ocupacao igual a de 2025. */
    OTIMISTA("Otimista");

    private final String rotulo;

    Cenario(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
