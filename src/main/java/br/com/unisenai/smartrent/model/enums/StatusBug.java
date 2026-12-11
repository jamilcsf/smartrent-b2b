package br.com.unisenai.smartrent.model.enums;

/** Triagem de um relato pelo admin. */
public enum StatusBug {
    NOVO("Novo"),
    EM_ANALISE("Em análise"),
    RESOLVIDO("Resolvido"),
    DESCARTADO("Descartado");

    public final String rotulo;

    StatusBug(String rotulo) {
        this.rotulo = rotulo;
    }
}
