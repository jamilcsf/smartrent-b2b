package br.com.unisenai.smartrent.service.mercado;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Previsao reproduzivel, sem IA e sem estado: mesmo dado, mesma resposta.
 *
 * <pre>
 * diaria(m,q,c)      = diaria2025(m) x (diaria do tamanho / diaria do mercado) x tendencia(c) x estrategia
 * ocupacao(m,q,c)    = ocupacao2025(m) + (ocupacao do tamanho - ocupacao do mercado) + delta(c), de 0 a 100
 * faturamento(m,q,c) = faturamento2025(m) x (faturamento do tamanho / faturamento do mercado) x fator(c)
 * </pre>
 *
 * <p>Fator de faturamento: provavel usa a variacao publicada; otimista acompanha a alta da diaria;
 * conservador reduz na mesma proporcao da queda de ocupacao do mes. O faturamento tipico e uma mediana: nao e
 * diaria x ocupacao x dias.
 */
@Component
public class MotorPrevisao {

    private static final MathContext PRECISAO = MathContext.DECIMAL64;
    private static final BigDecimal CEM = new BigDecimal("100");

    public List<PrevisaoMes> prever(DadosMercado d, GrupoQuartos grupo, Estrategia estrategia,
                                    YearMonth inicio, int meses) {
        List<PrevisaoMes> previsao = new ArrayList<>(meses);
        for (int i = 0; i < meses; i++) {
            previsao.add(mes(d, grupo, estrategia, inicio.plusMonths(i)));
        }
        return previsao;
    }

    /** Quanto a diaria do mes (1 a 12) fica acima ou abaixo da diaria media do ano-base. */
    public BigDecimal fatorSazonalidade(DadosMercado d, int mes) {
        return d.meses().get(mes).diaria().divide(d.anual().diaria(), 2, RoundingMode.HALF_UP);
    }

    private PrevisaoMes mes(DadosMercado d, GrupoQuartos grupo, Estrategia estrategia, YearMonth quando) {
        DadosMercado.MesBase base = d.meses().get(quando.getMonthValue());
        DadosMercado.Recorte tamanho = d.quartos().get(grupo);
        DadosMercado.Variacao tendencia = d.tendencia();

        BigDecimal diariaDoTamanho = base.diaria().multiply(tamanho.diaria())
                .divide(d.anual().diaria(), PRECISAO);
        BigDecimal faturamentoDoTamanho = base.faturamento().multiply(tamanho.faturamentoAnual())
                .divide(d.anual().faturamento(), PRECISAO);
        BigDecimal ocupacaoDoTamanho = base.ocupacao().add(tamanho.ocupacao().subtract(d.anual().ocupacao()));
        BigDecimal altaDiaria = fator(tendencia.diariaPct());
        BigDecimal quedaOcupacao = tendencia.ocupacaoPp();

        // Conservador: o faturamento cai na mesma proporcao da ocupacao do mes.
        BigDecimal proporcaoOcupacao = base.ocupacao().signum() == 0 ? BigDecimal.ZERO
                : base.ocupacao().add(quedaOcupacao).max(BigDecimal.ZERO).divide(base.ocupacao(), PRECISAO);

        Map<Cenario, PrevisaoMes.Valores> cenarios = new EnumMap<>(Cenario.class);
        cenarios.put(Cenario.CONSERVADOR, valores(diariaDoTamanho, estrategia,
                ocupacaoDoTamanho.add(quedaOcupacao), faturamentoDoTamanho.multiply(proporcaoOcupacao)));
        cenarios.put(Cenario.PROVAVEL, valores(diariaDoTamanho.multiply(altaDiaria), estrategia,
                ocupacaoDoTamanho.add(quedaOcupacao),
                faturamentoDoTamanho.multiply(fator(tendencia.faturamentoPct()))));
        cenarios.put(Cenario.OTIMISTA, valores(diariaDoTamanho.multiply(altaDiaria), estrategia,
                ocupacaoDoTamanho, faturamentoDoTamanho.multiply(altaDiaria)));
        return new PrevisaoMes(quando, base.diaria(), cenarios);
    }

    private static BigDecimal fator(BigDecimal percentual) {
        return BigDecimal.ONE.add(percentual.divide(CEM, PRECISAO));
    }

    private static PrevisaoMes.Valores valores(BigDecimal diaria, Estrategia estrategia, BigDecimal ocupacao,
                                               BigDecimal faturamento) {
        return new PrevisaoMes.Valores(
                diaria.multiply(estrategia.fator()).setScale(2, RoundingMode.HALF_UP),
                ocupacao.max(BigDecimal.ZERO).min(CEM).setScale(1, RoundingMode.HALF_UP),
                faturamento.setScale(2, RoundingMode.HALF_UP));
    }
}
