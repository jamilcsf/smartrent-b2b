package br.com.unisenai.locanas.repository;

import br.com.unisenai.locanas.model.AuditoriaAnuncio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import br.com.unisenai.locanas.model.AuditoriaAnuncio;
import java.util.List;

@Repository
public interface AuditoriaAnuncioRepository extends JpaRepository<AuditoriaAnuncio, Long> {

    List<AuditoriaAnuncio> findByImovelIdOrderByDataHoraDesc(Long imovelId);
}
