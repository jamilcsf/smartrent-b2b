package br.com.unisenai.smartrent.model.enums;

/** Como o valor sugerido foi obtido; auditavel por exigencia do RF09. */
public enum OrigemCalculoPreco {
    /** A IA gerou ou ajustou o valor. */
    IA_GENERATIVA,
    /** Calculado so com os dados de mercado, sem IA. */
    MODELO_MERCADO,
    /** Sem dados de mercado e sem IA: regra fixa sobre o valor base. */
    FALLBACK_REGRA_NEGOCIO
}
