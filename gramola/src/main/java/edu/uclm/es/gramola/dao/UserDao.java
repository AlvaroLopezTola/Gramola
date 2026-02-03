package edu.uclm.es.gramola.dao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.uclm.es.gramola.model.User;

 @Repository
 public interface UserDao extends JpaRepository<User, String> {

    User findByEmailAndPwd(String email, String pwd);
    
    @Query("SELECT u FROM User u WHERE u.creationToken.id = :tokenId")
    User findByCreationTokenId(@Param("tokenId") String tokenId);
    
    User findByBar(String bar);

    User findFirstByClientId(String clientId);
}


