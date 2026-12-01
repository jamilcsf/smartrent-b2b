package br.com.unisenai.smartrent.model;

import br.com.unisenai.smartrent.model.enums.AutorAssistente;
import br.com.unisenai.smartrent.model.enums.OrigemResposta;
import br.com.unisenai.smartrent.security.AssistenteTextoConverter;
import jakarta.persistence.*;

import java.time.Instant;

/** Mensagem do historico do assistente de mercado. Nao faz parte das conversas do SmartChat. */
@Entity
@Table(name = "assistente_mensagens", indexes = @Index(name = "idx_assistente_usuario", columnList = "usuario_id, id"))
public class AssistenteMensagem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "autor", nullable = false, length = 12)
    private AutorAssistente autor;

    /** Nulo nas mensagens do gestor. */
    @Enumerated(EnumType.STRING)
    @Column(name = "origem", length = 10)
    private OrigemResposta origem;

    /** Cifrado em repouso (AES-256-GCM); ja gravado com e-mails e telefones mascarados. */
    @Convert(converter = AssistenteTextoConverter.class)
    @Column(name = "texto", nullable = false, columnDefinition = "TEXT")
    private String texto;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    protected AssistenteMensagem() {
    }

    public AssistenteMensagem(Long usuarioId, AutorAssistente autor, OrigemResposta origem, String texto,
                              Instant criadaEm) {
        this.usuarioId = usuarioId;
        this.autor = autor;
        this.origem = origem;
        this.texto = texto;
        this.criadaEm = criadaEm;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public AutorAssistente getAutor() {
        return autor;
    }

    public OrigemResposta getOrigem() {
        return origem;
    }

    public String getTexto() {
        return texto;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
