package br.com.unisenai.smartrent.repository;

import br.com.unisenai.smartrent.model.AssistenteMensagem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Historico do assistente. Toda consulta e por dono: ninguem le a conversa de outro. */
public interface AssistenteMensagemRepository extends JpaRepository<AssistenteMensagem, Long> {

    /** As mais recentes primeiro. */
    List<AssistenteMensagem> findTop100ByUsuarioIdOrderByIdDesc(Long usuarioId);

    /** O que vai como contexto para a IA, as mais recentes primeiro. */
    List<AssistenteMensagem> findTop6ByUsuarioIdOrderByIdDesc(Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from AssistenteMensagem m where m.usuarioId = :usuarioId")
    int apagarDoUsuario(@Param("usuarioId") Long usuarioId);
}
