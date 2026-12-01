package br.com.unisenai.smartrent.model;

import br.com.unisenai.smartrent.model.enums.TipoAlertaMercado;
import jakarta.persistence.*;

import java.time.Instant;

/** Registro de um aviso de mercado que ja virou notificacao: a restricao unica impede repeti-lo. */
@Entity
@Table(name = "mercado_alertas_enviados", uniqueConstraints = @UniqueConstraint(name = "uk_mercado_alerta",
        columnNames = {"usuario_id", "tipo", "imovel_id", "mes_referencia"}))
public class AlertaMercadoEnviado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 30)
    private TipoAlertaMercado tipo;

    /** 0 quando o aviso e do gestor, e nao de um imovel. */
    @Column(name = "imovel_id", nullable = false)
    private long imovelId;

    @Column(name = "mes_referencia", nullable = false, length = 7)
    private String mesReferencia;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected AlertaMercadoEnviado() {
    }

    public AlertaMercadoEnviado(Long usuarioId, TipoAlertaMercado tipo, long imovelId, String mesReferencia,
                                Instant criadoEm) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.imovelId = imovelId;
        this.mesReferencia = mesReferencia;
        this.criadoEm = criadoEm;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public TipoAlertaMercado getTipo() {
        return tipo;
    }

    public long getImovelId() {
        return imovelId;
    }

    public String getMesReferencia() {
        return mesReferencia;
    }
}
