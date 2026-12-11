package br.com.unisenai.smartrent.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Captura de tela (JPEG ja recodificado pelo servidor) de um relato de problema (V28). O id e o do relato. */
@Entity
@Table(name = "relatorios_bug_capturas")
public class RelatorioBugCaptura {

    @Id
    private Long id;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "conteudo", nullable = false, updatable = false)
    private byte[] conteudo;

    @Column(name = "largura", nullable = false, updatable = false)
    private int largura;

    @Column(name = "altura", nullable = false, updatable = false)
    private int altura;

    @Column(name = "tamanho", nullable = false, updatable = false)
    private int tamanho;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    public RelatorioBugCaptura() {
    }

    public RelatorioBugCaptura(Long bugId, byte[] conteudo, int largura, int altura, Instant criadoEm) {
        this.id = bugId;
        this.conteudo = conteudo;
        this.largura = largura;
        this.altura = altura;
        this.tamanho = conteudo.length;
        this.criadoEm = criadoEm;
    }

    public Long getId() { return id; }
    public byte[] getConteudo() { return conteudo; }
    public int getLargura() { return largura; }
    public int getAltura() { return altura; }
    public int getTamanho() { return tamanho; }
    public Instant getCriadoEm() { return criadoEm; }
}
