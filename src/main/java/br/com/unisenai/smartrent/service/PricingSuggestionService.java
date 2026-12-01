package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.service.mercado.ReferenciaPreco;

import java.math.BigDecimal;

/**
 * Sugestao de preco por IA. Interface propositalmente pequena: o provedor e o
 * modelo (hoje Groq/Llama) podem ser trocados escrevendo outra implementacao,
 * sem tocar nas regras de pre-publicacao.
 *
 * <p>A implementacao so <em>sugere</em>. Nada e salvo nem confirmado aqui: o
 * gestor revisa e confirma pela rota de preco, que registra a origem "IA".
 */
public interface PricingSuggestionService {

    /**
     * @throws PricingIndisponivelException se a IA falhar, estourar o tempo ou
     *                                      devolver algo inutilizavel; a mensagem
     *                                      e apropriada para exibir ao gestor
     */
    Sugestao sugerir(Imovel imovel);

    /**
     * Ajusta uma diaria de referencia de mercado pelas caracteristicas do imovel. Quem chama limita o quanto
     * o valor pode se afastar da referencia.
     *
     * @throws PricingIndisponivelException nas mesmas condicoes de {@link #sugerir}
     */
    Sugestao ajustar(Imovel imovel, ReferenciaPreco referencia);

    record Sugestao(BigDecimal valor, String justificativa, String modelo) {
    }

    class PricingIndisponivelException extends RuntimeException {
        public PricingIndisponivelException(String mensagem) {
            super(mensagem);
        }

        public PricingIndisponivelException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}
