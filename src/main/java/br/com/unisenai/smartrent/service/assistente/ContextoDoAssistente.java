package br.com.unisenai.smartrent.service.assistente;

import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.repository.ImovelRepository;
import br.com.unisenai.smartrent.repository.MercadoRepository;
import br.com.unisenai.smartrent.service.MessageFilterService;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.LocalidadeCoberta;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import br.com.unisenai.smartrent.service.mercado.PrevisaoMes;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * UNICO lugar que decide o que a IA do assistente conhece: dados de mercado e caracteristicas dos imoveis do
 * gestor. Ficam de fora titulo, descricao, endereco, bairro, preco, receita, reservas e qualquer dado de pessoa.
 * Comodidades sao texto livre e passam pelo filtro de contatos.
 */
@Component
public class ContextoDoAssistente {

    static final int MAXIMO_DE_IMOVEIS = 20;

    private final MercadoRepository mercado;
    private final ImovelRepository imoveis;
    private final MotorPrevisao motor;
    private final MessageFilterService filtro;
    private final Clock clock;

    public ContextoDoAssistente(MercadoRepository mercado, ImovelRepository imoveis, MotorPrevisao motor,
                                MessageFilterService filtro, Clock clock) {
        this.mercado = mercado;
        this.imoveis = imoveis;
        this.motor = motor;
        this.filtro = filtro;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public String montar(Long usuarioId) {
        StringBuilder c = new StringBuilder();
        c.append("Hoje: ").append(LocalDate.now(clock)).append(".\n");
        mercado.carregar().ifPresentOrElse(d -> dadosDeMercado(c, d),
                () -> c.append("Dados de mercado indisponíveis.\n"));
        c.append("\nCARACTERÍSTICAS DOS IMÓVEIS DO GESTOR:\n");
        List<Imovel> meus = imoveis.findByUsuarioId(usuarioId).stream()
                .filter(Imovel::isAtivo)
                .sorted(Comparator.comparing(Imovel::getId))
                .limit(MAXIMO_DE_IMOVEIS)
                .toList();
        if (meus.isEmpty()) {
            c.append("Nenhum imóvel cadastrado.\n");
        }
        for (int i = 0; i < meus.size(); i++) {
            c.append("- Imóvel ").append(i + 1).append(": ").append(caracteristicas(meus.get(i))).append('\n');
        }
        return c.toString();
    }

    private void dadosDeMercado(StringBuilder c, DadosMercado d) {
        c.append("MERCADO DE CANASVIEIRAS. Fonte: Seazone, anúncios públicos do Airbnb, jan/2023 a set/2026. ")
                .append("São números de mercado (faturamento típico é mediana), não estimativa para um imóvel.\n");
        var a = d.anual();
        c.append("Ano ").append(a.ano()).append(": faturamento típico R$ ").append(a.faturamento().toBigInteger())
                .append(", ocupação ").append(a.ocupacao()).append("%, diária R$ ").append(a.diaria().toBigInteger())
                .append(", ").append(a.anuncios()).append(" anúncios.\n");
        var t = d.tendencia();
        c.append("2026 (jan–set) contra 2025, mesmos anúncios: faturamento ").append(t.faturamentoPct())
                .append("%, ocupação ").append(t.ocupacaoPp()).append(" p.p., diária ").append(t.diariaPct())
                .append("%.\n");
        c.append("Alta temporada: janeiro, fevereiro e março. Baixa temporada: maio, junho e agosto.\n");
        c.append("Por tamanho em 2025:\n");
        for (GrupoQuartos g : GrupoQuartos.values()) {
            var q = d.quartos().get(g);
            c.append("- ").append(g.rotulo()).append(": diária R$ ").append(q.diaria().toBigInteger())
                    .append(", ocupação ").append(q.ocupacao()).append("%, faturamento no ano R$ ")
                    .append(q.faturamentoAnual().toBigInteger()).append(".\n");
        }
        c.append("Mês a mês em 2025, todos os tamanhos (faturamento publicado; ocupação e diária lidas de gráfico):\n");
        d.meses().values().forEach(m -> c.append("- mês ").append(m.mes()).append(": R$ ")
                .append(m.faturamento().toBigInteger()).append(", ").append(m.ocupacao()).append("%, diária R$ ")
                .append(m.diaria().toBigInteger()).append('\n'));
        c.append("Previsão do SmartRent (estimativa, cenário provável), diária e ocupação por tamanho:\n");
        YearMonth agora = YearMonth.now(clock);
        for (GrupoQuartos g : GrupoQuartos.values()) {
            c.append("- ").append(g.rotulo()).append(": ").append(motor
                    .prever(d, g, Estrategia.MERCADO, agora, 12).stream()
                    .map(ContextoDoAssistente::resumo)
                    .collect(Collectors.joining("; "))).append('\n');
        }
        var indicadores = mercado.indicadores();
        c.append("Outros números publicados:\n");
        indicadores.forEach(i -> c.append("- ").append(descricaoDoGrupo(i.grupo())).append(": ").append(i.rotulo())
                .append(" ").append(i.valor()).append('\n'));
    }

    private static String resumo(PrevisaoMes m) {
        var v = m.cenarios().get(Cenario.PROVAVEL);
        return m.mes() + " R$ " + v.diaria().toBigInteger() + " e " + v.ocupacao() + "%";
    }

    private static String descricaoDoGrupo(String grupo) {
        return switch (grupo) {
            case "SETEMBRO_2026" -> "Canasvieiras em setembro/2026";
            case "VERAO_2025_26" -> "Canasvieiras no verão 2025/26";
            case "FLORIANOPOLIS_2025" -> "Cidade de Florianópolis em 2025 (estudo da FGV a pedido do Airbnb)";
            default -> grupo;
        };
    }

    private String caracteristicas(Imovel i) {
        StringBuilder s = new StringBuilder();
        s.append(i.getTipoImovel()).append(", ").append(i.getNumeroQuartos()).append(" quartos, ")
                .append(i.getNumeroBanheiros()).append(" banheiros");
        if (i.getMetragemQuadrada() != null) {
            s.append(", ").append(i.getMetragemQuadrada()).append(" m²");
        }
        if (i.getVagasGaragem() != null) {
            s.append(", ").append(i.getVagasGaragem()).append(" vagas");
        }
        s.append(", até ").append(i.getCapacidadeHospedes()).append(" hóspedes");
        if (i.getComodidades() != null && !i.getComodidades().isEmpty()) {
            s.append(", comodidades: ").append(i.getComodidades().stream()
                    .map(x -> MessageFilterService.semMarcadores(filtro.filtrar(x).texto()))
                    .collect(Collectors.joining(", ")));
        }
        s.append(LocalidadeCoberta.cobre(i) ? " (em Canasvieiras)" : " (fora de Canasvieiras, sem dados de mercado)");
        return s.toString();
    }
}
