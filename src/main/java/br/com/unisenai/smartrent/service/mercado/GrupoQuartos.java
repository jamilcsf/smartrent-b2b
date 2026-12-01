package br.com.unisenai.smartrent.service.mercado;

/** Os tres recortes por tamanho publicados pelo relatorio. */
public enum GrupoQuartos {
    STUDIO_1("Studio e 1 quarto"),
    DOIS("2 quartos"),
    TRES_OU_MAIS("3 quartos ou mais");

    private final String rotulo;

    GrupoQuartos(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }

    /** Sem quartos informados ou zero (studio) entra no primeiro grupo. */
    public static GrupoQuartos de(Integer quartos) {
        if (quartos == null || quartos <= 1) {
            return STUDIO_1;
        }
        return quartos == 2 ? DOIS : TRES_OU_MAIS;
    }
}
