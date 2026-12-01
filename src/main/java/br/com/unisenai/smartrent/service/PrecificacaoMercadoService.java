package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.enums.OrigemCalculoPreco;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.LocalidadeCoberta;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import br.com.unisenai.smartrent.service.mercado.ReferenciaPreco;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Optional;

/**
 * Sugestao de diaria em duas camadas (RF08). Onde ha dados de mercado, o numero base e calculado pelo
 * {@link MotorPrevisao} e a IA so o ajusta pelas caracteristicas do imovel, no maximo
 * {@value #AJUSTE_MAXIMO_PERCENTUAL}%; sem IA, vale a referencia. Onde nao ha dados, a IA sugere sozinha.
 */
@Service
public class PrecificacaoMercadoService {

    static final int AJUSTE_MAXIMO_PERCENTUAL = 15;
    static final String MODELO_SEM_IA = "modelo-mercado";

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final BigDecimal FAIXA = BigDecimal.valueOf(AJUSTE_MAXIMO_PERCENTUAL, 2);
    /** Antecedencia usada para escolher o mes da diaria unica: quem confirma o preco vende as semanas seguintes. */
    private static final int DIAS_DE_ANTECEDENCIA = 15;
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final MercadoRepository repositorio;
    private final MotorPrevisao motor;
    private final PricingSuggestionService ia;
    private final Clock clock;

    public PrecificacaoMercadoService(MercadoRepository repositorio, MotorPrevisao motor,
                                      PricingSuggestionService ia, Clock clock) {
        this.repositorio = repositorio;
        this.motor = motor;
        this.ia = ia;
        this.clock = clock;
    }

    /**
     * @param referencia       nulo quando nao ha dados de mercado para o imovel
     * @param ajustePercentual quanto o valor difere da referencia; nulo sem referencia
     * @param ajusteLimitado   a IA pediu mais que a faixa permitida e o valor foi cortado
     */
    public record Resultado(BigDecimal valor, String justificativa, String modelo, OrigemCalculoPreco origem,
                            ReferenciaPreco referencia, BigDecimal ajustePercentual, boolean ajusteLimitado) {
    }

    /** Mes para o qual vale a diaria unica do imovel. */
    public YearMonth mesDeReferencia() {
        return YearMonth.from(LocalDate.now(clock).plusDays(DIAS_DE_ANTECEDENCIA));
    }

    /** Referencia de mercado do imovel no mes; vazio fora da area coberta ou sem dados no banco. */
    public Optional<ReferenciaPreco> referencia(Imovel imovel, Estrategia estrategia, YearMonth mes) {
        if (!LocalidadeCoberta.cobre(imovel)) {
            return Optional.empty();
        }
        return repositorio.carregar().map(dados -> montar(dados, imovel, estrategia, mes));
    }

    public Resultado sugerir(Imovel imovel, Estrategia estrategia) {
        return sugerir(imovel, estrategia, mesDeReferencia());
    }

    /**
     * @throws PricingSuggestionService.PricingIndisponivelException apenas sem dados de mercado e com a IA fora;
     *         com dados de mercado sempre ha um valor
     */
    public Resultado sugerir(Imovel imovel, Estrategia estrategia, YearMonth mes) {
        Optional<ReferenciaPreco> encontrada = referencia(imovel, estrategia, mes);
        if (encontrada.isEmpty()) {
            var s = ia.sugerir(imovel);
            return new Resultado(s.valor(), s.justificativa(), s.modelo(), OrigemCalculoPreco.IA_GENERATIVA,
                    null, null, false);
        }
        ReferenciaPreco referencia = encontrada.get();
        try {
            return limitar(ia.ajustar(imovel, referencia), referencia);
        } catch (PricingSuggestionService.PricingIndisponivelException e) {
            return new Resultado(referencia.valor(), justificativaDoSistema(referencia), MODELO_SEM_IA,
                    OrigemCalculoPreco.MODELO_MERCADO, referencia, new BigDecimal("0.00"), false);
        }
    }

    private ReferenciaPreco montar(DadosMercado dados, Imovel imovel, Estrategia estrategia, YearMonth mes) {
        GrupoQuartos grupo = GrupoQuartos.de(imovel.getNumeroQuartos());
        BigDecimal valor = motor.prever(dados, grupo, estrategia, mes, 1).get(0)
                .cenarios().get(Cenario.PROVAVEL).diaria();
        return new ReferenciaPreco(mes, estrategia, valor, motor.fatorSazonalidade(dados, mes.getMonthValue()),
                grupo, LocalidadeCoberta.tipoAproximado(imovel.getTipoImovel()));
    }

    private static Resultado limitar(PricingSuggestionService.Sugestao s, ReferenciaPreco referencia) {
        BigDecimal base = referencia.valor();
        BigDecimal margem = base.multiply(FAIXA);
        BigDecimal minimo = base.subtract(margem).setScale(2, RoundingMode.HALF_UP);
        BigDecimal maximo = base.add(margem).setScale(2, RoundingMode.HALF_UP);
        BigDecimal valor = s.valor().max(minimo).min(maximo);
        boolean limitado = valor.compareTo(s.valor()) != 0;
        BigDecimal percentual = valor.subtract(base).multiply(CEM).divide(base, 2, RoundingMode.HALF_UP);
        String justificativa = limitado
                ? s.justificativa() + " (Ajuste da IA limitado a " + AJUSTE_MAXIMO_PERCENTUAL + "% da referência.)"
                : s.justificativa();
        return new Resultado(valor, justificativa, s.modelo(), OrigemCalculoPreco.IA_GENERATIVA, referencia,
                percentual, limitado);
    }

    private static String justificativaDoSistema(ReferenciaPreco r) {
        return "Referência de mercado de Canasvieiras para "
                + r.mes().getMonth().getDisplayName(TextStyle.FULL, PT_BR) + "/" + r.mes().getYear()
                + " (" + r.grupo().rotulo() + ", estratégia " + r.estrategia().rotulo()
                + ", cenário provável). Sem ajuste por características: a IA não está disponível.";
    }
}
