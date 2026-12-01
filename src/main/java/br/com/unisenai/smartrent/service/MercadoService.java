package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.MercadoDtos;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.LocalidadeCoberta;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import br.com.unisenai.smartrent.service.mercado.PrevisaoMes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Leitura da area "Mercado": painel de Canasvieiras e previsao por imovel. Nada e gravado. */
@Service
public class MercadoService {

    static final int MESES_DA_PREVISAO = 12;
    static final String SEM_COBERTURA = "Ainda não há dados de mercado para este bairro. "
            + "A previsão vale para Canasvieiras, Florianópolis/SC.";
    static final String SEM_DADOS = "Os dados de mercado não estão disponíveis neste ambiente.";

    private final MercadoRepository repositorio;
    private final MotorPrevisao motor;
    private final ImovelAcesso acesso;
    private final Clock clock;

    public MercadoService(MercadoRepository repositorio, MotorPrevisao motor, ImovelAcesso acesso, Clock clock) {
        this.repositorio = repositorio;
        this.motor = motor;
        this.acesso = acesso;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MercadoDtos.Painel painel(Usuario gestor) {
        acesso.exigirGestor(gestor);
        List<MercadoRepository.LinhaMensal> serie = repositorio.serie();
        return new MercadoDtos.Painel(repositorio.anuais(), serie, repositorio.quartos(), repositorio.variacoes(),
                repositorio.bairros(), repositorio.indicadores(), repositorio.fontes(),
                repositorio.carregar().map(d -> retrospectivo(d, serie)).orElse(null));
    }

    @Transactional(readOnly = true)
    public MercadoDtos.Previsao previsao(Usuario gestor, Long imovelId, Estrategia estrategia) {
        Imovel imovel = acesso.doGestor(gestor, imovelId);
        if (!LocalidadeCoberta.cobre(imovel)) {
            return indisponivel(imovel, SEM_COBERTURA);
        }
        DadosMercado dados = repositorio.carregar().orElse(null);
        if (dados == null) {
            return indisponivel(imovel, SEM_DADOS);
        }
        GrupoQuartos grupo = GrupoQuartos.de(imovel.getNumeroQuartos());
        List<PrevisaoMes> previsao = motor.prever(dados, grupo, estrategia, YearMonth.now(clock), MESES_DA_PREVISAO);
        List<MercadoDtos.Mes> meses = previsao.stream()
                .map(p -> new MercadoDtos.Mes(p.mes().toString(),
                        motor.fatorSazonalidade(dados, p.mes().getMonthValue()),
                        p.cenarios().get(Cenario.CONSERVADOR),
                        p.cenarios().get(Cenario.PROVAVEL),
                        p.cenarios().get(Cenario.OTIMISTA)))
                .toList();
        return new MercadoDtos.Previsao(true, null, imovel.getId(), imovel.getTitulo(), grupo.rotulo(),
                estrategia.name(), LocalidadeCoberta.tipoAproximado(imovel.getTipoImovel()),
                imovel.getValorDiariaBase(), meses,
                new MercadoDtos.Totais(total(previsao, Cenario.CONSERVADOR), total(previsao, Cenario.PROVAVEL),
                        total(previsao, Cenario.OTIMISTA)));
    }

    private static MercadoDtos.Previsao indisponivel(Imovel imovel, String motivo) {
        return new MercadoDtos.Previsao(false, motivo, imovel.getId(), imovel.getTitulo(), null, null, false,
                imovel.getValorDiariaBase(), List.of(), null);
    }

    private static BigDecimal total(List<PrevisaoMes> previsao, Cenario cenario) {
        return previsao.stream().map(p -> p.cenarios().get(cenario).faturamento())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Compara, nos meses ja fechados do ano em curso, "repetir o ano-base" com o cenario provavel (todos os
     * anuncios, sem recorte por tamanho). Nulo quando nao ha mes para comparar.
     */
    static MercadoDtos.Retrospectivo retrospectivo(DadosMercado dados, List<MercadoRepository.LinhaMensal> serie) {
        Map<Integer, MercadoRepository.LinhaMensal> recentes = serie.stream()
                .filter(l -> l.ano() == MercadoRepository.ANO_TENDENCIA
                        && l.diaria() != null && l.ocupacao() != null && l.diaria().signum() > 0)
                .collect(Collectors.toMap(MercadoRepository.LinhaMensal::mes, l -> l));
        if (recentes.isEmpty()) {
            return null;
        }
        BigDecimal alta = BigDecimal.ONE.add(dados.tendencia().diariaPct().movePointLeft(2));
        double diariaRepetir = 0;
        double diariaProvavel = 0;
        double ocupacaoRepetir = 0;
        double ocupacaoProvavel = 0;
        for (var real : recentes.values()) {
            DadosMercado.MesBase base = dados.meses().get(real.mes());
            diariaRepetir += erroPercentual(base.diaria(), real.diaria());
            diariaProvavel += erroPercentual(base.diaria().multiply(alta), real.diaria());
            ocupacaoRepetir += base.ocupacao().subtract(real.ocupacao()).abs().doubleValue();
            ocupacaoProvavel += base.ocupacao().add(dados.tendencia().ocupacaoPp())
                    .subtract(real.ocupacao()).abs().doubleValue();
        }
        int n = recentes.size();
        return new MercadoDtos.Retrospectivo(n,
                new MercadoDtos.Erro(media(diariaRepetir, n), media(ocupacaoRepetir, n)),
                new MercadoDtos.Erro(media(diariaProvavel, n), media(ocupacaoProvavel, n)));
    }

    private static double erroPercentual(BigDecimal previsto, BigDecimal real) {
        return previsto.subtract(real).abs().divide(real, MathContext.DECIMAL64).movePointRight(2).doubleValue();
    }

    private static BigDecimal media(double soma, int n) {
        return BigDecimal.valueOf(soma / n).setScale(2, RoundingMode.HALF_UP);
    }
}
