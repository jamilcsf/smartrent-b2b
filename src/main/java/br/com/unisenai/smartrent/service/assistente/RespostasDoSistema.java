package br.com.unisenai.smartrent.service.assistente;

import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Respostas prontas para as perguntas comuns, montadas com os dados do banco quando nao ha IA. */
@Component
public class RespostasDoSistema {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final MercadoRepository mercado;
    private final MotorPrevisao motor;
    private final Clock clock;

    public RespostasDoSistema(MercadoRepository mercado, MotorPrevisao motor, Clock clock) {
        this.mercado = mercado;
        this.motor = motor;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public String responder(String pergunta) {
        DadosMercado d = mercado.carregar().orElse(null);
        if (d == null) {
            return "Os dados de mercado não estão disponíveis agora.";
        }
        String p = normalizar(pergunta);
        if (contem(p, "baixa temporada", "baixa", "fraco", "pior")) {
            return "A baixa temporada de Canasvieiras em 2025 foi em maio, junho e agosto. Em agosto, o mês mais fraco, "
                    + "o faturamento típico de um anúncio foi de " + reais(d.meses().get(8).faturamento())
                    + ", com ocupação de " + pct(d.meses().get(8).ocupacao()) + ".";
        }
        if (contem(p, "temporada", "melhor mes", "verao", "quando")) {
            return "A alta temporada de Canasvieiras é de janeiro a março. Em janeiro de 2025 o faturamento típico de um "
                    + "anúncio foi de " + reais(d.meses().get(1).faturamento()) + ", com ocupação de "
                    + pct(d.meses().get(1).ocupacao()) + " (fonte: Seazone).";
        }
        if (contem(p, "diaria", "preco", "cobrar", "valor")) {
            return diarias(d);
        }
        if (contem(p, "ocupacao", "ocupado", "lotacao")) {
            return "Em 2025 a ocupação média em Canasvieiras foi de " + pct(d.anual().ocupacao()) + ". De janeiro a "
                    + "setembro de 2026, os mesmos anúncios tiveram variação de " + sinal(d.tendencia().ocupacaoPp())
                    + " pontos percentuais.";
        }
        if (contem(p, "faturamento", "faturar", "rende", "receita", "ganhar")) {
            return "Faturamento típico em 2025 (mediana dos anúncios, não é promessa para o seu imóvel): "
                    + Stream.of(GrupoQuartos.values())
                    .map(g -> g.rotulo() + ", " + reais(d.quartos().get(g).faturamentoAnual()))
                    .collect(Collectors.joining("; ")) + ".";
        }
        if (contem(p, "2026", "tendencia", "como esta", "mudou")) {
            return "De janeiro a setembro de 2026, contra o mesmo período de 2025 e com os mesmos anúncios: faturamento "
                    + sinal(d.tendencia().faturamentoPct()) + "%, ocupação " + sinal(d.tendencia().ocupacaoPp())
                    + " pontos percentuais e diária " + sinal(d.tendencia().diariaPct()) + "%.";
        }
        if (contem(p, "fonte", "de onde", "airbnb", "seazone", "fgv")) {
            return "Os números de Canasvieiras são do relatório da Seazone, feito com anúncios públicos do Airbnb. O "
                    + "contexto da cidade é do estudo da FGV a pedido do Airbnb. Detalhes na página Fontes e metodologia.";
        }
        return "Sem a IA, consigo responder sobre: alta temporada, baixa temporada, diária de referência, ocupação, "
                + "faturamento por tamanho, como está 2026 e fontes dos dados.";
    }

    private String diarias(DadosMercado d) {
        YearMonth mes = YearMonth.from(LocalDate.now(clock).plusDays(15));
        return "Referência de diária para " + mes.getMonth().getDisplayName(TextStyle.FULL, PT_BR) + "/" + mes.getYear()
                + " (estimativa, cenário provável): "
                + Stream.of(GrupoQuartos.values())
                .map(g -> g.rotulo() + ", " + reais(motor.prever(d, g, Estrategia.MERCADO, mes, 1).get(0)
                        .cenarios().get(Cenario.PROVAVEL).diaria()))
                .collect(Collectors.joining("; "))
                + ". Veja os 12 meses do seu imóvel em Mercado, Previsão por imóvel.";
    }

    private static boolean contem(String texto, String... termos) {
        return Stream.of(termos).anyMatch(texto::contains);
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String reais(BigDecimal v) {
        boolean inteiro = v.stripTrailingZeros().scale() <= 0;
        return "R$ " + String.format(PT_BR, inteiro ? "%,.0f" : "%,.2f", v);
    }

    private static String pct(BigDecimal v) {
        return String.format(PT_BR, "%.1f%%", v);
    }

    private static String sinal(BigDecimal v) {
        return (v.signum() > 0 ? "+" : "") + String.format(PT_BR, "%.1f", v);
    }
}
