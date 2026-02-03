package edu.uclm.es.gramola.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;

import edu.uclm.es.gramola.dao.QueuedSongDao;
import edu.uclm.es.gramola.dao.PriceDao;
import edu.uclm.es.gramola.dao.UserDao;
import edu.uclm.es.gramola.model.QueuedSong;
import edu.uclm.es.gramola.model.Price;
import edu.uclm.es.gramola.model.User;

import java.util.List;

@Service
public class QueueService {
    @Autowired private QueuedSongDao queuedSongDao;
    @Autowired private PriceDao priceDao;
    @Autowired private UserDao userDao;

    /**
      Se ejecuta cada 5 segundos para sincronizar
     * el estado de la cola local con lo que realmente suena en Spotify.
     */
    @Scheduled(fixedDelay = 5000)
    public void autoPlayPaidSongs() {
        List<User> bars = userDao.findAll(); // Itera por todos los bares registrados
        for (User bar : bars) {
            if (bar.getSpotifyToken() == null || bar.getSpotifyToken().isEmpty()) continue;
            
            String barId = bar.getBar();
            if (barId == null) continue;

            List<QueuedSong> cola = getQueueByBar(barId);

            // Consulta a la API de Spotify: ¿Qué está sonando ahora mismo?
            String spotifyToken = bar.getSpotifyToken();
            String playerUrl = "https://api.spotify.com/v1/me/player/currently-playing";
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + spotifyToken);
            RestTemplate restTemplate = new RestTemplate();
            
            String currentTrackId = null;
            try {
                java.util.Map playerState = restTemplate.getForObject(playerUrl, java.util.Map.class);
                if (playerState != null && playerState.containsKey("item")) {
                    java.util.Map item = (java.util.Map) playerState.get("item");
                    if (item != null && item.containsKey("id")) {
                        currentTrackId = (String) item.get("id"); // ID de la canción actual en Spotify
                    }
                }
            } catch (Exception e) { /* Si Spotify no responde, se ignora este ciclo */ }

            // Lógica de transición de estados:
            for (QueuedSong s : cola) {
                // 1. Si la canción estaba en cola ('queued') y Spotify dice que está sonando -> Pasar a 'playing'
                if ("queued".equals(s.getStatus())) {
                    if (currentTrackId != null && s.getTrackId() != null && s.getTrackId().equalsIgnoreCase(currentTrackId)) {
                        updateStatus(s.getId(), "playing");
                    }
                }
            }
            
            for (QueuedSong s : cola) {
                // 2. Si la canción estaba como 'playing' pero ya no coincide con lo que suena -> Pasar a 'finished'
                if ("playing".equals(s.getStatus()) && (currentTrackId == null || !s.getTrackId().equals(currentTrackId))) {
                    updateStatus(s.getId(), "finished");
                }
            }
        }
    }

    /**
     * Registra una canción nueva. Evita duplicados si la canción ya está en proceso
     * (pending o paid) pero permite re-encolar si ya terminó de sonar.
     */
    public QueuedSong enqueueSong(String barId, String trackId, String trackName, String artist, String albumImage) {
        QueuedSong song = new QueuedSong();
        song.setBarId(barId); song.setTrackId(trackId);
        song.setTrackName(trackName); song.setArtist(artist);
        song.setAlbumImage(albumImage); song.setStatus("pending");

        List<QueuedSong> cola = queuedSongDao.findByBarIdOrderByCreatedAtAsc(barId);
        
        // Verificación de duplicados para no cobrar dos veces por lo mismo simultáneamente
        boolean exists = cola.stream().anyMatch(s -> s.getTrackId().equals(trackId) && !"playing".equals(s.getStatus()));
        if (exists) {
            return cola.stream().filter(s -> s.getTrackId().equals(trackId) && !"playing".equals(s.getStatus())).findFirst().orElse(null);
        }

        // Limpieza preventiva de intentos fallidos previos
        cola.stream()
            .filter(s -> s.getTrackId().equals(trackId) && ("pending".equals(s.getStatus()) || "paid".equals(s.getStatus())))
            .forEach(s -> queuedSongDao.delete(s));

        return queuedSongDao.save(song);
    }

    /**
     * Vincula el ID de transacción de Stripe y activa la canción para ser reproducida
     */
    public QueuedSong markAsPaid(Long queueId, String transactionId) {
        QueuedSong song = queuedSongDao.findById(queueId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Canción no encontrada"));
        song.setStatus("paid");
        song.setPaymentTransactionId(transactionId);
        return queuedSongDao.save(song);
    }

    /**
     * Busca la canción más antigua que ha sido pagada y está esperando turno
     */
    public QueuedSong getNextToPlay(String barId) {
        return queuedSongDao.findFirstByBarIdAndStatusOrderByCreatedAtAsc(barId, "paid");
    }

    /**
     * Cambia el estado 
     */
    public QueuedSong updateStatus(Long queueId, String status) {
        QueuedSong song = queuedSongDao.findById(queueId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Canción no encontrada"));
        song.setStatus(status);
        return queuedSongDao.save(song);
    }

    /**
     * Devuelve la lista completa de la cola de un bar ordenado por antigüedad
     */
    public List<QueuedSong> getQueueByBar(String barId) {
        return queuedSongDao.findByBarIdOrderByCreatedAtAsc(barId);
    }

    /**
     * Consulta el precio unitario configurado para las canciones en la base de datos
     */
    public Double getSongPrice() {
        Price price = priceDao.findById("song")
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Precio no configurado"));
        return price.getAmount();
    }
}
