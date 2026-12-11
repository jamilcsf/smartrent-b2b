package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.model.RelatorioBug;
import br.com.unisenai.smartrent.model.enums.StatusBug;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RelatorioBugRepository extends JpaRepository<RelatorioBug, Long>, JpaSpecificationExecutor<RelatorioBug> {

    long countByStatus(StatusBug status);
}
