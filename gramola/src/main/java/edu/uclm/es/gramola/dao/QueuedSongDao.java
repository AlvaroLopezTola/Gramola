package edu.uclm.es.gramola.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import edu.uclm.es.gramola.model.QueuedSong;

import java.util.List;

@Repository
public interface QueuedSongDao extends JpaRepository<QueuedSong, Long> {
    
    List<QueuedSong> findByBarIdAndStatusOrderByCreatedAtAsc(String barId, String status);
    
    List<QueuedSong> findByBarIdOrderByCreatedAtAsc(String barId);
    
    QueuedSong findFirstByBarIdAndStatusOrderByCreatedAtAsc(String barId, String status);
}
