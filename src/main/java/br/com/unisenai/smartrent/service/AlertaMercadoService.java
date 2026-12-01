package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.MercadoDtos.AlertaMercado;
import br.com.unisenai.smartrent.model.AlertaMercadoEnviado;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.model.enums.TipoAlertaMercado;
import br.com.unisenai.smartrent.repository.AlertaMercadoEnviadoRepository;
import br.com.unisenai.smartrent.repository.ImovelRepository;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.repository.UsuarioRepository;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.LocalidadeCoberta;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Avisos de mercado do gestor: alta temporada chegando e diaria muito fora da referencia. A tela calcula na hora;
 * o sino recebe cada aviso uma unica vez por mes de referencia.
 */
@Service
public class AlertaMercadoService {

    /** Janeiro a marco, conforme o relatorio de mercado. */
    static final int DIAS_DE_ANTECEDENCIA = 45;
    /** A diaria precisa ficar MAIS que isto acima ou abaixo da referencia. */
    static final BigDecimal DESVIO_TOLERADO = new BigDecimal("0.25");

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ImovelRepository imoveis;
    private final MercadoRepository mercado;
    private final MotorPrevisao motor;
    private final AlertaMercadoEnviadoRepository enviados;
    private final UsuarioRepository usuarios;
    private final NotificacaoService notificacoes;
    private final ImovelAcesso acesso;
    private final Clock clock;

    public AlertaMercadoService(ImovelRepository imoveis, MercadoRepository mercado, MotorPrevisao motor,
                                AlertaMercadoEnviadoRepository enviados, UsuarioRepository usuarios,
                                NotificacaoService notificacoes, ImovelAcesso acesso, Clock clock) {
        this.imoveis = imoveis;
        this.mercado = mercado;
        this.motor = motor;
        this.enviados = enviados;
        this.usuarios = usuarios;
        this.notificacoes = notificacoes;
        this.acesso = acesso;
        this.clock = clock;
    }

    /** Avisos validos agora, para a tela. Nada e gravado. */
    @Transactional(readOnly = true)
    public List<AlertaMercado> listar(Usuario gestor) {
        acesso.exigirGestor(gestor);
        return calcular(gestor.getId());
    }

    /**
     * Transforma em notificacao o que ainda nao foi avisado.
     *
     * @return quantas notificacoes foram criadas
     */
    @Transactional
    public int notificar(Long usuarioId) {
        Usuario u = usuarios.findById(usuarioId).orElse(null);
        if (u == null || !u.isAtivo()
                || (u.getPapel() != PapelUsuario.ANFITRIAO && u.getPapel() != PapelUsuario.ADMIN)) {
            return 0;
        }
        int criadas = 0;
        for (AlertaMercado a : calcular(usuarioId)) {
            long imovel = a.imovelId() == null ? 0 : a.imovelId();
            if (enviados.existsByUsuarioIdAndTipoAndImovelIdAndMesReferencia(usuarioId, a.tipo(), imovel,
                    a.mesReferencia())) {
                continue;
            }
            enviados.save(new AlertaMercadoEnviado(usuarioId, a.tipo(), imovel, a.mesReferencia(), clock.instant()));
            notificacoes.criar(u, a.imovelId(), a.titulo(), a.mensagem(), a.link());
            criadas++;
        }
        return criadas;
    }

    private List<AlertaMercado> calcular(Long usuarioId) {
        List<Imovel> cobertos = imoveis.findByUsuarioId(usuarioId).stream()
                .filter(i -> i.isAtivo() && LocalidadeCoberta.cobre(i))
                .toList();
        List<AlertaMercado> alertas = new ArrayList<>();
        if (cobertos.isEmpty()) {
            return alertas;
        }
        LocalDate hoje = LocalDate.now(clock);
        altaTemporada(hoje, alertas);
        mercado.carregar().ifPresent(dados -> {
            for (Imovel i : cobertos) {
                precoForaDaReferencia(dados, i, YearMonth.from(hoje), alertas);
            }
        });
        return alertas;
    }

    private static void altaTemporada(LocalDate hoje, List<AlertaMercado> alertas) {
        LocalDate inicio = LocalDate.of(hoje.getYear() + 1, 1, 1);
        long dias = ChronoUnit.DAYS.between(hoje, inicio);
        if (dias > DIAS_DE_ANTECEDENCIA) {
            return;
        }
        alertas.add(new AlertaMercado(TipoAlertaMercado.ALTA_TEMPORADA, null, YearMonth.from(inicio).toString(),
                "Alta temporada em " + dias + (dias == 1 ? " dia" : " dias"),
                "De janeiro a março é a alta temporada de Canasvieiras. Revise as diárias dos seus imóveis no bairro "
                        + "antes de " + DATA.format(inicio) + ".",
                "/mercado.html?aba=previsao"));
    }

    private void precoForaDaReferencia(DadosMercado dados, Imovel imovel, YearMonth mes, List<AlertaMercado> alertas) {
        BigDecimal preco = imovel.getValorDiariaBase();
        if (preco == null) {
            return;
        }
        GrupoQuartos grupo = GrupoQuartos.de(imovel.getNumeroQuartos());
        BigDecimal referencia = motor.prever(dados, grupo, Estrategia.MERCADO, mes, 1).get(0)
                .cenarios().get(Cenario.PROVAVEL).diaria();
        BigDecimal diferenca = preco.subtract(referencia);
        if (diferenca.abs().compareTo(referencia.multiply(DESVIO_TOLERADO)) <= 0) {
            return;
        }
        boolean abaixo = diferenca.signum() < 0;
        BigDecimal percentual = diferenca.abs().multiply(BigDecimal.valueOf(100))
                .divide(referencia, 1, RoundingMode.HALF_UP);
        String mensagem = imovel.getTitulo() + ": a diária de " + reais(preco) + " está "
                + String.format(PT_BR, "%.1f", percentual) + "% " + (abaixo ? "abaixo" : "acima")
                + " da referência de mercado de " + mes.getMonth().getDisplayName(TextStyle.FULL, PT_BR) + "/"
                + mes.getYear() + " (" + reais(referencia) + ", " + grupo.rotulo() + ")."
                + (LocalidadeCoberta.tipoAproximado(imovel.getTipoImovel())
                        ? " Referência aproximada para este tipo de imóvel." : "")
                + " Com um preço só, o aviso pode mudar com a temporada.";
        alertas.add(new AlertaMercado(abaixo ? TipoAlertaMercado.DIARIA_ABAIXO : TipoAlertaMercado.DIARIA_ACIMA,
                imovel.getId(), mes.toString(), "Diária " + (abaixo ? "abaixo" : "acima") + " do mercado", mensagem,
                "/mercado.html?aba=previsao&imovel=" + imovel.getId()));
    }

    private static String reais(BigDecimal valor) {
        return "R$ " + String.format(PT_BR, "%,.2f", valor);
    }
}
