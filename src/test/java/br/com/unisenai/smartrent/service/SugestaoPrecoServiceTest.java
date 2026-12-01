package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.SugestaoPreco;
import br.com.unisenai.smartrent.model.enums.OrigemCalculoPreco;
import br.com.unisenai.smartrent.repository.SugestaoPrecoRepository;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.ReferenciaPreco;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SugestaoPrecoServiceTest {

    @Mock
    private PrecificacaoMercadoService precificacao;

    @Mock
    private SugestaoPrecoRepository sugestaoPrecoRepository;

    @InjectMocks
    private SugestaoPrecoService sugestaoPrecoService;

    private static Imovel imovel() {
        Imovel imovel = new Imovel();
        imovel.setId(1L);
        return imovel;
    }

    private void salvarDevolvendo() {
        when(sugestaoPrecoRepository.save(any(SugestaoPreco.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("CT09 - Acionar o cálculo de contingência quando a IA retorna erro")
    void deveAcionarContingenciaQuandoIaFalhar() {
        // RNF04: a chamada externa e simulada, o build nao depende de rede.
        when(precificacao.sugerir(any(), eq(Estrategia.MERCADO), any()))
                .thenThrow(new PricingSuggestionService.PricingIndisponivelException("IA indisponivel"));
        salvarDevolvendo();

        SugestaoPreco sugestao = sugestaoPrecoService.gerarSugestaoPreco(
                imovel(), LocalDate.of(2027, 1, 10), new BigDecimal("200.00"));

        assertEquals(OrigemCalculoPreco.FALLBACK_REGRA_NEGOCIO, sugestao.getOrigemCalculo());
        assertEquals(0, new BigDecimal("220.000").compareTo(sugestao.getValorSugerido()));
        assertEquals(0, new BigDecimal("10.00").compareTo(sugestao.getPercentualAjuste()));
        assertNull(sugestao.getFatorSazonalidade());
    }

    @Test
    @DisplayName("CT1227 - RF08: com dados de mercado a sugestao usa o mes pedido e grava os fatores")
    void comMercado() {
        var referencia = new ReferenciaPreco(YearMonth.of(2027, 1), Estrategia.MERCADO, new BigDecimal("901.75"),
                new BigDecimal("1.49"), GrupoQuartos.DOIS, false);
        when(precificacao.sugerir(any(), eq(Estrategia.MERCADO), eq(YearMonth.of(2027, 1))))
                .thenReturn(new PrecificacaoMercadoService.Resultado(new BigDecimal("901.75"), "mercado",
                        "modelo-mercado", OrigemCalculoPreco.MODELO_MERCADO, referencia,
                        new BigDecimal("0.00"), false));
        salvarDevolvendo();

        SugestaoPreco s = sugestaoPrecoService.gerarSugestaoPreco(
                imovel(), LocalDate.of(2027, 1, 10), new BigDecimal("600.00"));

        assertEquals(OrigemCalculoPreco.MODELO_MERCADO, s.getOrigemCalculo());
        assertEquals(new BigDecimal("901.75"), s.getValorSugerido());
        assertEquals(new BigDecimal("1.49"), s.getFatorSazonalidade());
        assertEquals(new BigDecimal("1.00"), s.getFatorMicrogeografia());
        assertEquals("mercado", s.getJustificativaIa());
        assertEquals("modelo-mercado", s.getModeloIaUtilizado());
        assertEquals(new BigDecimal("50.29"), s.getPercentualAjuste());
    }

    @Test
    @DisplayName("CT1228 - Percentual que nao cabe na coluna (valor base minusculo) fica vazio em vez de quebrar a gravacao")
    void percentualEnorme() {
        when(precificacao.sugerir(any(), any(), any())).thenReturn(new PrecificacaoMercadoService.Resultado(
                new BigDecimal("900.00"), "ok", "m", OrigemCalculoPreco.IA_GENERATIVA, null, null, false));
        salvarDevolvendo();

        SugestaoPreco s = sugestaoPrecoService.gerarSugestaoPreco(
                imovel(), LocalDate.of(2027, 1, 10), new BigDecimal("1.00"));

        assertNull(s.getPercentualAjuste());
    }

    private static <T> T eq(T valor) {
        return org.mockito.ArgumentMatchers.eq(valor);
    }
}
