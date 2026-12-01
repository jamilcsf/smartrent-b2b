package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.SugestaoPrecoLoteResponse;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.service.erro.ValidacaoAnuncioException;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Sugestao de preco em lote (mercado e IA), a partir do Painel do Gestor.
 *
 * <p>So le e sugere: nenhuma sugestao e gravada. Confirmar e uma acao
 * explicita do gestor sobre cada imovel (rota de preco, origem IA).
 */
@Service
public class PrecificacaoLoteService {

    static final int MAXIMO_POR_LOTE = 20;

    private final ImovelAcesso acesso;
    private final PrecificacaoMercadoService precificacao;

    public PrecificacaoLoteService(ImovelAcesso acesso, PrecificacaoMercadoService precificacao) {
        this.acesso = acesso;
        this.precificacao = precificacao;
    }

    @Transactional(readOnly = true)
    public SugestaoPrecoLoteResponse sugerir(Usuario gestor, List<Long> ids, Estrategia estrategia) {
        Estrategia escolhida = estrategia == null ? Estrategia.MERCADO : estrategia;
        acesso.exigirGestor(gestor);
        if (ids == null || ids.isEmpty()) {
            throw new ValidacaoAnuncioException("Selecione ao menos um imóvel.");
        }
        List<Long> unicos = new ArrayList<>(new LinkedHashSet<>(ids));
        if (unicos.size() > MAXIMO_POR_LOTE) {
            throw new ValidacaoAnuncioException("Selecione no máximo " + MAXIMO_POR_LOTE + " imóveis por vez.");
        }

        // Propriedade e checada para TODOS antes de chamar a IA: um id alheio
        // derruba o pedido inteiro com 403, sem gastar chamadas.
        List<Imovel> imoveis = unicos.stream().map(id -> acesso.doGestor(gestor, id)).toList();

        List<SugestaoPrecoLoteResponse.Item> itens = new ArrayList<>();
        for (Imovel i : imoveis) {
            if (!i.getStatus().prePublicacao()) {
                itens.add(falha(i, "A sugestão de preço vale para imóveis em pré-publicação. "
                        + "Altere o preço pela edição do anúncio."));
                continue;
            }
            try {
                itens.add(sugestao(i, precificacao.sugerir(i, escolhida)));
            } catch (PricingSuggestionService.PricingIndisponivelException e) {
                itens.add(falha(i, e.getMessage()));
            }
        }
        return new SugestaoPrecoLoteResponse(itens);
    }

    private static SugestaoPrecoLoteResponse.Item sugestao(Imovel i, PrecificacaoMercadoService.Resultado r) {
        var ref = r.referencia();
        var referencia = ref == null ? null : new SugestaoPrecoLoteResponse.Referencia(ref.mes().toString(),
                ref.valor(), ref.estrategia().name(), ref.grupo().rotulo(), r.ajustePercentual(),
                r.ajusteLimitado(), ref.tipoAproximado());
        return new SugestaoPrecoLoteResponse.Item(i.getId(), i.getTitulo(), i.getStatus(),
                i.getValorDiariaBase(), r.valor(), r.justificativa(), r.modelo(), r.origem(), referencia, null);
    }

    private static SugestaoPrecoLoteResponse.Item falha(Imovel i, String erro) {
        return new SugestaoPrecoLoteResponse.Item(i.getId(), i.getTitulo(), i.getStatus(),
                i.getValorDiariaBase(), null, null, null, null, null, erro);
    }
}
