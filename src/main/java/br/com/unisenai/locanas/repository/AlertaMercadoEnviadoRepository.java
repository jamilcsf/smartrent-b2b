package br.com.unisenai.locanas.repository;

import br.com.unisenai.locanas.model.AlertaMercadoEnviado;
import br.com.unisenai.locanas.model.enums.TipoAlertaMercado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertaMercadoEnviadoRepository extends JpaRepository<AlertaMercadoEnviado, Long> {

    boolean existsByUsuarioIdAndTipoAndImovelIdAndMesReferencia(Long usuarioId, TipoAlertaMercado tipo,
                                                                long imovelId, String mesReferencia);
}
