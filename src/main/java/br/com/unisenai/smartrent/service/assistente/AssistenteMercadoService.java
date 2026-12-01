package br.com.unisenai.smartrent.service.assistente;

import br.com.unisenai.smartrent.dto.AssistenteDtos;
import br.com.unisenai.smartrent.model.AssistenteMensagem;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.AutorAssistente;
import br.com.unisenai.smartrent.model.enums.OrigemResposta;
import br.com.unisenai.smartrent.repository.AssistenteMensagemRepository;
import br.com.unisenai.smartrent.service.AnaliseComportamentoChat;
import br.com.unisenai.smartrent.service.ImovelAcesso;
import br.com.unisenai.smartrent.service.LimitadorDeTaxa;
import br.com.unisenai.smartrent.service.MessageFilterService;
import br.com.unisenai.smartrent.service.Sanitizador;
import br.com.unisenai.smartrent.service.TextosPoliticas;
import br.com.unisenai.smartrent.service.erro.AcessoNegadoException;
import br.com.unisenai.smartrent.service.erro.LimiteExcedidoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Assistente de mercado do gestor. Separado do SmartChat (tabela, rota e regras proprias).
 *
 * <p>Privacidade: a pergunta tem e-mails e telefones mascarados ANTES de ser gravada ou enviada, e o historico que
 * volta como contexto passa pelo mesmo filtro. O que a IA conhece alem disso e decidido pelo
 * {@link ContextoDoAssistente}.
 */
@Service
public class AssistenteMercadoService {

    static final int LIMITE_POR_MINUTO = 10;
    static final int LIMITE_POR_DIA = 100;
    static final int MAXIMO_DA_PERGUNTA = 500;
    static final int MAXIMO_DA_RESPOSTA = 1500;

    private final AssistenteMensagemRepository mensagens;
    private final AssistenteIa ia;
    private final ContextoDoAssistente contexto;
    private final RespostasDoSistema respostas;
    private final MessageFilterService filtro;
    private final LimitadorDeTaxa limitador;
    private final AnaliseComportamentoChat analise;
    private final ImovelAcesso acesso;
    private final TextosPoliticas textos;
    private final Clock clock;

    public AssistenteMercadoService(AssistenteMensagemRepository mensagens, AssistenteIa ia,
                                    ContextoDoAssistente contexto, RespostasDoSistema respostas,
                                    MessageFilterService filtro, LimitadorDeTaxa limitador,
                                    AnaliseComportamentoChat analise, ImovelAcesso acesso, TextosPoliticas textos,
                                    Clock clock) {
        this.mensagens = mensagens;
        this.ia = ia;
        this.contexto = contexto;
        this.respostas = respostas;
        this.filtro = filtro;
        this.limitador = limitador;
        this.analise = analise;
        this.acesso = acesso;
        this.textos = textos;
        this.clock = clock;
    }

    /** Historico (do mais antigo ao mais novo) e a situacao de uso. Ler e permitido mesmo com restricao. */
    public AssistenteDtos.Conversa conversa(Usuario gestor) {
        acesso.exigirGestor(gestor);
        List<AssistenteDtos.Mensagem> historico = new ArrayList<>(
                mensagens.findTop100ByUsuarioIdOrderByIdDesc(gestor.getId()).stream()
                        .map(AssistenteDtos.Mensagem::de).toList());
        Collections.reverse(historico);
        return new AssistenteDtos.Conversa(textos.get("assistente.aviso"), restricao(gestor), historico);
    }

    /**
     * Sem transacao em volta: a chamada externa pode demorar e nao deve segurar conexao com o banco. A pergunta fica
     * gravada mesmo que a resposta falhe.
     */
    public AssistenteDtos.Troca perguntar(Usuario gestor, String texto) {
        acesso.exigirGestor(gestor);
        String motivo = restricao(gestor);
        if (motivo != null) {
            throw new AcessoNegadoException(motivo);
        }
        String limpo = Sanitizador.texto(texto);
        if (limpo == null || limpo.isBlank()) {
            throw new IllegalArgumentException("Escreva uma pergunta.");
        }
        if (limpo.length() > MAXIMO_DA_PERGUNTA) {
            throw new IllegalArgumentException("A pergunta pode ter no máximo " + MAXIMO_DA_PERGUNTA + " caracteres.");
        }
        if (!limitador.permitir("assistente:min:" + gestor.getId(), LIMITE_POR_MINUTO, Duration.ofMinutes(1))) {
            throw new LimiteExcedidoException("Muitas perguntas seguidas. Aguarde um instante.");
        }
        if (!limitador.permitir("assistente:dia:" + gestor.getId(), LIMITE_POR_DIA, Duration.ofDays(1))) {
            throw new LimiteExcedidoException("Você atingiu o limite diário de perguntas ao assistente.");
        }

        String pergunta = mascarar(limpo);
        List<AssistenteIa.Turno> anteriores = new ArrayList<>(
                mensagens.findTop6ByUsuarioIdOrderByIdDesc(gestor.getId()).stream()
                        .map(m -> new AssistenteIa.Turno(m.getAutor() == AutorAssistente.GESTOR, mascarar(m.getTexto())))
                        .toList());
        Collections.reverse(anteriores);
        AssistenteMensagem gravada = gravar(gestor, AutorAssistente.GESTOR, null, pergunta);

        OrigemResposta origem = OrigemResposta.IA;
        String resposta;
        try {
            resposta = tratar(ia.responder(contexto.montar(gestor.getId()), anteriores, pergunta));
        } catch (AssistenteIa.IaIndisponivelException e) {
            resposta = "";
        }
        if (resposta.isBlank()) {
            origem = OrigemResposta.SISTEMA;
            resposta = respostas.responder(pergunta);
        }
        AssistenteMensagem devolvida = gravar(gestor, AutorAssistente.ASSISTENTE, origem, resposta);
        return new AssistenteDtos.Troca(AssistenteDtos.Mensagem.de(gravada), AssistenteDtos.Mensagem.de(devolvida));
    }

    /** Apaga o historico do proprio usuario. */
    @Transactional
    public void limpar(Usuario gestor) {
        acesso.exigirGestor(gestor);
        mensagens.apagarDoUsuario(gestor.getId());
    }

    /** Segue as regras de envio do SmartChat; nulo quando o usuario pode perguntar. */
    private String restricao(Usuario u) {
        if (!u.isAtivo()) {
            return "Sua conta está suspensa.";
        }
        if (!u.isEmailVerificado()) {
            return "Confirme o seu e-mail para usar o assistente.";
        }
        if (analise.limiteRestrito(u.getId())) {
            return "Seu envio no SmartChat está temporariamente restrito. O assistente volta quando a restrição terminar.";
        }
        return null;
    }

    private AssistenteMensagem gravar(Usuario u, AutorAssistente autor, OrigemResposta origem, String texto) {
        return mensagens.save(new AssistenteMensagem(u.getId(), autor, origem, texto, clock.instant()));
    }

    private String mascarar(String texto) {
        return MessageFilterService.semMarcadores(filtro.filtrar(texto).texto());
    }

    /** Resposta da IA vira texto puro e limitado. */
    private static String tratar(String resposta) {
        String limpa = Sanitizador.texto(resposta);
        if (limpa == null) {
            return "";
        }
        return limpa.length() > MAXIMO_DA_RESPOSTA ? limpa.substring(0, MAXIMO_DA_RESPOSTA) : limpa;
    }
}
