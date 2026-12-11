package br.com.unisenai.smartrent.model.enums;

/** O que a pessoa acha que deu errado; ajuda a triar sem ler o texto todo. */
public enum CategoriaBug {
    VISUAL("Visual"),
    FUNCIONAL("Não funciona"),
    DESEMPENHO("Lento ou travando"),
    OUTRO("Outro");

    public final String rotulo;

    CategoriaBug(String rotulo) {
        this.rotulo = rotulo;
    }
}
