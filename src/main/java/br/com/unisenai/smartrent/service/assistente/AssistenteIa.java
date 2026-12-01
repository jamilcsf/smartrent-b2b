package br.com.unisenai.smartrent.service.assistente;

import java.util.List;

/**
 * IA que responde perguntas sobre o mercado. Interface pequena para o provedor poder ser trocado. Quem chama e
 * responsavel por so entregar texto ja livre de dados pessoais.
 */
public interface AssistenteIa {

    /**
     * @param contexto  dados em que a resposta pode se apoiar
     * @param historico trocas anteriores, da mais antiga para a mais nova
     * @throws IaIndisponivelException sem chave, falha de rede, tempo esgotado ou resposta vazia
     */
    String responder(String contexto, List<Turno> historico, String pergunta);

    record Turno(boolean doGestor, String texto) {
    }

    class IaIndisponivelException extends RuntimeException {
        public IaIndisponivelException(String mensagem) {
            super(mensagem);
        }

        public IaIndisponivelException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}
