package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.model.RelatorioBugCaptura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface RelatorioBugCapturaRepository extends JpaRepository<RelatorioBugCaptura, Long> {

    /** Quais destes relatos tem captura (sem carregar os bytes). */
    @Query("select c.id from RelatorioBugCaptura c where c.id in :ids")
    List<Long> idsComCaptura(@Param("ids") Collection<Long> ids);
}
