package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.repository.ImovelRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Uma vez por dia (e logo depois de subir) leva os avisos de mercado ao sino de cada gestor. Rodar de novo nao
 * repete aviso. Cada gestor e processado isoladamente: a falha de um nao trava os demais.
 */
@Component
public class AlertaMercadoJob {

    private static final Logger log = LoggerFactory.getLogger(AlertaMercadoJob.class);

    private final ImovelRepository imoveis;
    private final AlertaMercadoService alertas;

    public AlertaMercadoJob(ImovelRepository imoveis, AlertaMercadoService alertas) {
        this.imoveis = imoveis;
        this.alertas = alertas;
    }

    @Scheduled(fixedDelayString = "${smartrent.jobs.alertas-mercado-intervalo-ms:86400000}",
            initialDelayString = "${smartrent.jobs.alertas-mercado-atraso-ms:60000}")
    public void executar() {
        for (Long usuarioId : imoveis.idsDeDonosDeImoveisAtivos()) {
            try {
                alertas.notificar(usuarioId);
            } catch (RuntimeException e) {
                log.error("Avisos de mercado falharam para o usuario {}; tentara de novo na proxima execucao.",
                        usuarioId, e);
            }
        }
    }
}
