package br.com.unisenai.locanas.model.enums;

/** Como o gestor chegou ao preco confirmado. */
public enum OrigemPreco {
    MANUAL,
    IA,
    /** Referencia de mercado aceita sem ajuste de IA. */
    MERCADO
}
