package br.com.unisenai.smartrent.dto;

import br.com.unisenai.smartrent.model.enums.TipoAlertaMercado;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.mercado.PrevisaoMes;

import java.math.BigDecimal;
import java.util.List;

/** Respostas da area "Mercado" (somente gestor e admin). */
public final class MercadoDtos {

    private MercadoDtos() {
    }

    /** Tudo o que as telas Mercado e Fontes e metodologia mostram. */
    public record Painel(
            List<MercadoRepository.LinhaAnual> anuais,
            List<MercadoRepository.LinhaMensal> serie,
            List<MercadoRepository.LinhaQuartos> quartos,
            List<MercadoRepository.LinhaVariacao> variacoes,
            List<MercadoRepository.LinhaBairro> bairros,
            List<MercadoRepository.LinhaIndicador> indicadores,
            List<MercadoRepository.Fonte> fontes,
            Retrospectivo retrospectivo) {
    }

    /**
     * Erro medio, mes a mes, de duas formas de prever o ano em curso a partir do ano-base. O cenario provavel usa a
     * tendencia medida no proprio periodo: a comparacao NAO e uma validacao independente.
     *
     * @param meses quantos meses entraram na comparacao
     */
    public record Retrospectivo(int meses, Erro repetirAnoAnterior, Erro cenarioProvavel) {
    }

    /** Erro absoluto medio: da diaria em % e da ocupacao em pontos percentuais. */
    public record Erro(BigDecimal diariaPct, BigDecimal ocupacaoPp) {
    }

    /**
     * Previsao de 12 meses de um imovel. Com {@code disponivel = false} so {@code motivo} e a identificacao
     * do imovel vem preenchidos.
     */
    public record Previsao(
            boolean disponivel,
            String motivo,
            Long imovelId,
            String titulo,
            String grupo,
            String estrategia,
            boolean tipoAproximado,
            BigDecimal diariaAtual,
            List<Mes> meses,
            Totais faturamentoTotal) {
    }

    /** @param mes "2026-12" */
    public record Mes(
            String mes,
            BigDecimal fatorSazonalidade,
            PrevisaoMes.Valores conservador,
            PrevisaoMes.Valores provavel,
            PrevisaoMes.Valores otimista) {
    }

    /**
     * Aviso de mercado ao gestor.
     *
     * @param imovelId      nulo no aviso que nao e de um imovel
     * @param mesReferencia "2026-12": o mes de que o aviso fala
     */
    public record AlertaMercado(TipoAlertaMercado tipo, Long imovelId, String mesReferencia, String titulo,
                                String mensagem, String link) {
    }

    /** Soma dos 12 meses de faturamento tipico, por cenario. */
    public record Totais(BigDecimal conservador, BigDecimal provavel, BigDecimal otimista) {
    }
}
