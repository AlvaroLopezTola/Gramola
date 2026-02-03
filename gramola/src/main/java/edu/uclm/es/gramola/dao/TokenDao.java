package edu.uclm.es.gramola.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import edu.uclm.es.gramola.model.Token;

@Repository
public interface TokenDao extends JpaRepository<Token, String> {
    // Puedes añadir métodos personalizados si lo necesitas
}
