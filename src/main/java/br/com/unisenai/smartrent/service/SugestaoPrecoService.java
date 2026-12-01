package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.SugestaoPreco;
import br.com.unisenai.smartrent.model.enums.OrigemCalculoPreco;
import br.com.unisenai.smartrent.repository.SugestaoPrecoRepository;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class SugestaoPrecoService {

    /** Acrescimo aplicado quando nao ha dados de mercado e a IA nao responde (RF09). */
    private static final BigDecimal FATOR_CONTINGENCIA = new BigDecimal("1.10");
    /** Onde ha dados de mercado, a microgeografia e o proprio bairro de referencia. */
    private static final BigDecimal FATOR_BAIRRO_DE_REFERENCIA = new BigDecimal("1.00");
    /** Maior valor que cabe em {@code percentual_ajuste numeric(5,2)}. */
    private static final BigDecimal PERCENTUAL_MAXIMO = new BigDecimal("999.99");

    private final PrecificacaoMercadoService precificacao;
    private final SugestaoPrecoRepository sugestaoPrecoRepository;

    public SugestaoPrecoService(PrecificacaoMercadoService precificacao,
                                SugestaoPrecoRepository sugestaoPrecoRepository) {
        this.precificacao = precificacao;
        this.sugestaoPrecoRepository = sugestaoPrecoRepository;
    }

    public SugestaoPreco gerarSugestaoPreco(Imovel imovel, LocalDate dataRef, BigDecimal valorBase) {
        SugestaoPreco sugestao = new SugestaoPreco();
        sugestao.setImovel(imovel);
        sugestao.setDataReferencia(dataRef);
        sugestao.setValorBase(valorBase);

        try {
            var resultado = precificacao.sugerir(imovel, Estrategia.MERCADO, YearMonth.from(dataRef));
            sugestao.setValorSugerido(resultado.valor());
            sugestao.setOrigemCalculo(resultado.origem());
            sugestao.setJustificativaIa(resultado.justificativa());
            sugestao.setModeloIaUtilizado(resultado.modelo());
            if (resultado.referencia() != null) {
                sugestao.setFatorSazonalidade(resultado.referencia().fatorSazonalidade());
                sugestao.setFatorMicrogeografia(FATOR_BAIRRO_DE_REFERENCIA);
            }
        } catch (PricingSuggestionService.PricingIndisponivelException e) {
            // Regra de contingencia: sem dados de mercado e com a IA fora (RF09).
            sugestao.setValorSugerido(valorBase.multiply(FATOR_CONTINGENCIA));
            sugestao.setOrigemCalculo(OrigemCalculoPreco.FALLBACK_REGRA_NEGOCIO);
        }

        sugestao.setPercentualAjuste(calcularPercentualAjuste(valorBase, sugestao.getValorSugerido()));
        return sugestaoPrecoRepository.save(sugestao);
    }

    /** Variacao percentual do valor sugerido em relacao a base, para auditoria. */
    private BigDecimal calcularPercentualAjuste(BigDecimal base, BigDecimal sugerido) {
        if (base == null || sugerido == null || base.signum() == 0) {
            return null;
        }
        BigDecimal percentual = sugerido.subtract(base)
                .multiply(BigDecimal.valueOf(100))
                .divide(base, 2, RoundingMode.HALF_UP);
        return percentual.abs().compareTo(PERCENTUAL_MAXIMO) > 0 ? null : percentual;
    }
}
