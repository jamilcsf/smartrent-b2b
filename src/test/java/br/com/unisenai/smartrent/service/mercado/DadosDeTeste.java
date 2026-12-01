package br.com.unisenai.smartrent.service.mercado;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Copia em memoria dos valores de 2025 gravados na V23 (o MercadoRepositoryTest confere a migration). */
public final class DadosDeTeste {

    private static final String[] FATURAMENTO = {"12340", "9132", "5226", "3547", "1968", "1616", "1955", "1590",
            "2478", "2725", "3140", "6520"};
    private static final String[] OCUPACAO = {"93.2", "87.1", "74.3", "59.9", "49.7", "42.4", "52.0", "44.8",
            "57.1", "56.7", "56.4", "61.8"};
    private static final String[] DIARIA = {"696", "581", "432", "338", "262", "246", "218", "200", "233", "247",
            "325", "611"};

    private DadosDeTeste() {
    }

    public static DadosMercado canasvieiras() {
        return montar(null);
    }

    public static DadosMercado comOcupacaoMensal(BigDecimal ocupacao) {
        return montar(ocupacao);
    }

    private static DadosMercado montar(BigDecimal ocupacaoFixa) {
        Map<Integer, DadosMercado.MesBase> meses = new LinkedHashMap<>();
        for (int i = 0; i < 12; i++) {
            meses.put(i + 1, new DadosMercado.MesBase(i + 1, n(FATURAMENTO[i]),
                    ocupacaoFixa == null ? n(OCUPACAO[i]) : ocupacaoFixa, n(DIARIA[i])));
        }
        Map<GrupoQuartos, DadosMercado.Recorte> quartos = Map.of(
                GrupoQuartos.STUDIO_1, new DadosMercado.Recorte(n("69.4"), n("346"), n("44616"), 516),
                GrupoQuartos.DOIS, new DadosMercado.Recorte(n("72.0"), n("558"), n("62288"), 333),
                GrupoQuartos.TRES_OU_MAIS, new DadosMercado.Recorte(n("64.3"), n("926"), n("83530"), 106));
        return new DadosMercado("Canasvieiras", meses, quartos,
                new DadosMercado.Anual(2025, n("69.8"), n("466"), n("52238"), 955),
                new DadosMercado.Variacao(n("-3.1"), n("-6.8"), n("8.2")));
    }

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }
}
