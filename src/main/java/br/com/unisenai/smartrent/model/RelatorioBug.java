package br.com.unisenai.smartrent.model;

import br.com.unisenai.smartrent.model.enums.CategoriaBug;
import br.com.unisenai.smartrent.model.enums.Dispositivo;
import br.com.unisenai.smartrent.model.enums.OrigemBug;
import br.com.unisenai.smartrent.model.enums.StatusBug;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Relato de problema enviado por quem usa o site (V27, ADR-011). A descricao e o contexto nao mudam depois de gravados;
 * so a triagem (status, nota interna, quem tratou) muda.
 */
@Entity
@Table(name = "relatorios_bug")
public class RelatorioBug {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Nulo quando quem relatou era visitante. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", updatable = false)
    private Usuario usuario;

    @Column(name = "papel", nullable = false, length = 12, updatable = false)
    private String papel;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 12, updatable = false)
    private CategoriaBug categoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "origem", nullable = false, length = 8, updatable = false)
    private OrigemBug origem;

    @Column(name = "descricao", nullable = false, length = 1000, updatable = false)
    private String descricao;

    @Column(name = "pagina", length = 80, updatable = false)
    private String pagina;

    @Enumerated(EnumType.STRING)
    @Column(name = "dispositivo", nullable = false, length = 8, updatable = false)
    private Dispositivo dispositivo;

    @Column(name = "tela", length = 11, updatable = false)
    private String tela;

    @Column(name = "user_agent", length = 200, updatable = false)
    private String userAgent;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    private StatusBug status;

    @Column(name = "nota_admin", length = 500)
    private String notaAdmin;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tratado_por_id")
    private Usuario tratadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    public RelatorioBug() {
    }

    public RelatorioBug(Usuario usuario, String papel, CategoriaBug categoria, OrigemBug origem, String descricao,
                        String pagina, Dispositivo dispositivo, String tela, String userAgent, Instant criadoEm) {
        this.usuario = usuario;
        this.papel = papel;
        this.categoria = categoria;
        this.origem = origem;
        this.descricao = descricao;
        this.pagina = pagina;
        this.dispositivo = dispositivo;
        this.tela = tela;
        this.userAgent = userAgent;
        this.status = StatusBug.NOVO;
        this.criadoEm = criadoEm;
        this.atualizadoEm = criadoEm;
    }

    /** Triagem do admin: so status e nota mudam. */
    public void tratar(StatusBug novoStatus, String nota, Usuario admin, Instant agora) {
        this.status = novoStatus;
        this.notaAdmin = nota;
        this.tratadoPor = admin;
        this.atualizadoEm = agora;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getPapel() { return papel; }
    public CategoriaBug getCategoria() { return categoria; }
    public OrigemBug getOrigem() { return origem; }
    public String getDescricao() { return descricao; }
    public String getPagina() { return pagina; }
    public Dispositivo getDispositivo() { return dispositivo; }
    public String getTela() { return tela; }
    public String getUserAgent() { return userAgent; }
    public StatusBug getStatus() { return status; }
    public String getNotaAdmin() { return notaAdmin; }
    public Usuario getTratadoPor() { return tratadoPor; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
