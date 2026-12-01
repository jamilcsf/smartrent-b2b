package br.com.unisenai.smartrent.service.mercado;

import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.enums.TipoImovel;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Onde os dados de mercado valem: Canasvieiras, Florianopolis/SC, sem estimativa para outros bairros. */
public final class LocalidadeCoberta {

    /** A fonte cobre apartamentos e casas inteiros; kitnet e loft sao apartamentos. */
    private static final Set<TipoImovel> TIPOS_DA_FONTE =
            EnumSet.of(TipoImovel.APARTAMENTO, TipoImovel.CASA, TipoImovel.KITNET, TipoImovel.LOFT);

    private LocalidadeCoberta() {
    }

    public static boolean cobre(Imovel imovel) {
        Endereco e = imovel == null ? null : imovel.getEndereco();
        return e != null
                && "canasvieiras".equals(normalizar(e.getBairro()))
                && "florianopolis".equals(normalizar(e.getCidade()))
                && "sc".equals(normalizar(e.getEstado()));
    }

    /** Verdadeiro quando o tipo nao esta na amostra da fonte e a referencia deve ser lida com ressalva. */
    public static boolean tipoAproximado(TipoImovel tipo) {
        return tipo == null || !TIPOS_DA_FONTE.contains(tipo);
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
