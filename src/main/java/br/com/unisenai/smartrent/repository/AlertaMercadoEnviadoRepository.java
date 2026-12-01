package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.model.AlertaMercadoEnviado;
import br.com.unisenai.smartrent.model.enums.TipoAlertaMercado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertaMercadoEnviadoRepository extends JpaRepository<AlertaMercadoEnviado, Long> {

    boolean existsByUsuarioIdAndTipoAndImovelIdAndMesReferencia(Long usuarioId, TipoAlertaMercado tipo,
                                                                long imovelId, String mesReferencia);
}
