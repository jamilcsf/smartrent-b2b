package br.com.unisenai.smartrent.dto;

import br.com.unisenai.smartrent.model.AssistenteMensagem;
import br.com.unisenai.smartrent.model.enums.AutorAssistente;
import br.com.unisenai.smartrent.model.enums.OrigemResposta;

import java.time.Instant;
import java.util.List;

/** Assistente de mercado (somente gestor e admin). */
public final class AssistenteDtos {

    private AssistenteDtos() {
    }

    public record Pergunta(String texto) {
    }

    /** @param origem nula nas mensagens do gestor */
    public record Mensagem(AutorAssistente autor, OrigemResposta origem, String texto, Instant criadaEm) {

        public static Mensagem de(AssistenteMensagem m) {
            return new Mensagem(m.getAutor(), m.getOrigem(), m.getTexto(), m.getCriadaEm());
        }
    }

    /**
     * @param aviso     o que e enviado a IA (texto provisorio, pendente de revisao juridica)
     * @param restricao por que o usuario nao pode perguntar agora; nulo quando pode
     */
    public record Conversa(String aviso, String restricao, List<Mensagem> mensagens) {
    }

    /** A pergunta como foi gravada (ja mascarada) e a resposta. */
    public record Troca(Mensagem pergunta, Mensagem resposta) {
    }
}
