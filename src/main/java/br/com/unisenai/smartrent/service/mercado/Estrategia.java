package br.com.unisenai.smartrent.service.mercado;

import java.math.BigDecimal;

/**
 * Postura de preco escolhida pelo gestor. Os percentuais sao regra do SmartRent (nao vem da fonte de mercado)
 * e mudam somente a diaria: nao ha dado que diga quanto a ocupacao reage ao preco.
 */
public enum Estrategia {
    OCUPAR("Ocupar mais", "0.90"),
    MERCADO("Mercado", "1.00"),
    PREMIUM("Premium", "1.15");

    private final String rotulo;
    private final BigDecimal fator;

    Estrategia(String rotulo, String fator) {
        this.rotulo = rotulo;
        this.fator = new BigDecimal(fator);
    }

    public String rotulo() {
        return rotulo;
    }

    public BigDecimal fator() {
        return fator;
    }
}
