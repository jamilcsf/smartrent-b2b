package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.RelogioFalso;
import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.enums.OrigemCalculoPreco;
import br.com.unisenai.smartrent.model.enums.TipoImovel;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.mercado.DadosDeTeste;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Sugestao de diaria apoiada no mercado: referencia calculada, ajuste da IA limitado e funcionamento sem IA. */
@ExtendWith(MockitoExtension.class)
class PrecificacaoMercadoServiceTest {

    /** Dezembro/2027 nao existe na fonte: o mes usa dezembro/2025. 2 quartos, mercado = R$ 791,62. */
    private static final BigDecimal REFERENCIA_DEZEMBRO = new BigDecimal("791.62");

    @Mock
    private MercadoRepository repositorio;
    @Mock
    private PricingSuggestionService ia;

    private RelogioFalso relogio;
    private PrecificacaoMercadoService servico;

    @BeforeEach
    void preparar() {
        relogio = new RelogioFalso(LocalDateTime.of(2026, 12, 1, 12, 0));
        servico = new PrecificacaoMercadoService(repositorio, new MotorPrevisao(), ia, relogio);
    }

    private void comDados() {
        when(repositorio.carregar()).thenReturn(Optional.of(DadosDeTeste.canasvieiras()));
    }

    private static Imovel imovel(String bairro) {
        Imovel i = new Imovel();
        i.setId(1L);
        i.setTipoImovel(TipoImovel.APARTAMENTO);
        i.setNumeroQuartos(2);
        Endereco e = new Endereco();
        e.setBairro(bairro);
        e.setCidade("Florianopolis");
        e.setEstado("SC");
        i.setEndereco(e);
        return i;
    }

    private void iaResponde(String valor) {
        when(ia.ajustar(any(), any())).thenReturn(
                new PricingSuggestionService.Sugestao(new BigDecimal(valor), "Tem piscina.", "llama-teste"));
    }

    @Test
    @DisplayName("CT1220 - Ajuste da IA dentro da faixa e aceito, com o percentual sobre a referencia")
    void ajusteDentroDaFaixa() {
        comDados();
        iaResponde("830.00");

        var r = servico.sugerir(imovel("Canasvieiras"), Estrategia.MERCADO);

        assertEquals(new BigDecimal("830.00"), r.valor());
        assertEquals(REFERENCIA_DEZEMBRO, r.referencia().valor());
        assertEquals(YearMonth.of(2026, 12), r.referencia().mes());
        assertEquals(new BigDecimal("4.85"), r.ajustePercentual());
        assertFalse(r.ajusteLimitado());
        assertEquals(OrigemCalculoPreco.IA_GENERATIVA, r.origem());
        assertEquals("Tem piscina.", r.justificativa());
    }

    @Test
    @DisplayName("CT1221 - IA 40% acima ou abaixo: o valor e limitado a 15% da referencia e isso e sinalizado")
    void ajusteForaDaFaixa() {
        comDados();
        iaResponde("1108.27");
        var alto = servico.sugerir(imovel("Canasvieiras"), Estrategia.MERCADO);
        assertEquals(new BigDecimal("910.36"), alto.valor());
        assertEquals(new BigDecimal("15.00"), alto.ajustePercentual());
        assertTrue(alto.ajusteLimitado());
        assertTrue(alto.justificativa().contains("limitado"));

        iaResponde("474.97");
        var baixo = servico.sugerir(imovel("Canasvieiras"), Estrategia.MERCADO);
        assertEquals(new BigDecimal("672.88"), baixo.valor());
        assertEquals(new BigDecimal("-15.00"), baixo.ajustePercentual());
        assertTrue(baixo.ajusteLimitado());
    }

    @Test
    @DisplayName("CT1222 - Sem IA: fica a referencia de mercado, com origem propria e justificativa do sistema")
    void semIa() {
        comDados();
        when(ia.ajustar(any(), any())).thenThrow(new PricingSuggestionService.PricingIndisponivelException("fora"));

        var r = servico.sugerir(imovel("Canasvieiras"), Estrategia.MERCADO);

        assertEquals(REFERENCIA_DEZEMBRO, r.valor());
        assertEquals(OrigemCalculoPreco.MODELO_MERCADO, r.origem());
        assertEquals(new BigDecimal("0.00"), r.ajustePercentual());
        assertEquals("modelo-mercado", r.modelo());
        assertTrue(r.justificativa().contains("dezembro/2026"), r.justificativa());
        assertTrue(r.justificativa().contains("2 quartos"), r.justificativa());
    }

    @Test
    @DisplayName("CT1223 - Fora de Canasvieiras a IA sugere como antes e nao ha referencia")
    void foraDaCobertura() {
        when(ia.sugerir(any())).thenReturn(
                new PricingSuggestionService.Sugestao(new BigDecimal("300.00"), "ok", "llama-teste"));

        var r = servico.sugerir(imovel("Ingleses"), Estrategia.PREMIUM);

        assertEquals(new BigDecimal("300.00"), r.valor());
        assertNull(r.referencia());
        assertNull(r.ajustePercentual());
        assertEquals(OrigemCalculoPreco.IA_GENERATIVA, r.origem());
        verify(ia, never()).ajustar(any(), any());
        verifyNoInteractions(repositorio);
    }

    @Test
    @DisplayName("CT1224 - Sem dados de mercado no banco: nada de erro, a IA sugere como antes")
    void semDados() {
        when(repositorio.carregar()).thenReturn(Optional.empty());
        when(ia.sugerir(any())).thenReturn(
                new PricingSuggestionService.Sugestao(new BigDecimal("300.00"), "ok", "llama-teste"));

        assertNull(servico.sugerir(imovel("Canasvieiras"), Estrategia.MERCADO).referencia());
        assertTrue(servico.referencia(imovel("Canasvieiras"), Estrategia.MERCADO, YearMonth.of(2027, 1)).isEmpty());
    }

    @Test
    @DisplayName("CT1225 - Mes de referencia e o de hoje + 15 dias, inclusive na virada do ano")
    void mesDeReferencia() {
        assertEquals(YearMonth.of(2026, 12), servico.mesDeReferencia());
        relogio.avancar(java.time.Duration.ofDays(19)); // 20/12/2026
        assertEquals(YearMonth.of(2027, 1), servico.mesDeReferencia());
    }

    @Test
    @DisplayName("CT1226 - Referencia: estrategia aplicada, fator de sazonalidade e aviso de tipo aproximado")
    void referencia() {
        comDados();
        Imovel pousada = imovel("Canasvieiras");
        pousada.setTipoImovel(TipoImovel.POUSADA);

        var r = servico.referencia(pousada, Estrategia.PREMIUM, YearMonth.of(2027, 1)).orElseThrow();

        assertEquals(new BigDecimal("1037.01"), r.valor());
        assertEquals(new BigDecimal("1.49"), r.fatorSazonalidade());
        assertEquals(Estrategia.PREMIUM, r.estrategia());
        assertTrue(r.tipoAproximado());
    }
}
