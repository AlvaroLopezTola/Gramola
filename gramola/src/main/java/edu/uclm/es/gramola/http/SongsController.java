package edu.uclm.es.gramola.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.es.gramola.dao.UserDao;
import edu.uclm.es.gramola.model.User;
import edu.uclm.es.gramola.model.QueuedSong;
import edu.uclm.es.gramola.services.QueueService;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("songs")
@CrossOrigin(origins = { "http://localhost:4200", "http://127.0.0.1:4200" }, allowCredentials = "true")
public class SongsController {

    @Autowired
    private UserDao userDao;
    
    @Autowired
    private QueueService queueService;

    @Autowired
    private edu.uclm.es.gramola.services.PaymentService paymentService;

    /**
     * Busca canciones en Spotify usando el token del dueño del bar
     */
    @PostMapping("/search")
    public Map<String, Object> searchSongs(@RequestBody Map<String, Object> request) {
        String barId = (String) request.get("barId");
        String title = (String) request.get("title");
        String artist = (String) request.get("artist");

        if (barId == null || barId.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "barId is required");
        }

        // Obtener el usuario (dueño del bar) por nombre de bar
        User user = userDao.findByBar(barId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bar not found");
        }

        // Obtener el token de Spotify del usuario
        String spotifyToken = user.getSpotifyToken();
        if (spotifyToken == null || spotifyToken.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bar owner has no Spotify token");
        }

        // Llamar a Spotify API para buscar canciones
        return searchSpotify(spotifyToken, title, artist);
    }

    /**
     * Enqueue de una canción a la cola del bar
     */
    @PostMapping("/enqueue")
    public Map<String, Object> enqueueSong(@RequestBody Map<String, Object> request) {
        String barId = (String) request.get("barId");
        String trackId = (String) request.get("trackId");
        String trackName = (String) request.get("trackName");
        String artist = (String) request.get("artist");
        String albumImage = (String) request.get("albumImage");

        if (barId == null || trackId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "barId and trackId are required");
        }

        // Verificar que el bar existe
        User user = userDao.findByBar(barId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bar not found");
        }

        // Guardar la canción en la BD con estado "pending"
        QueuedSong queuedSong = queueService.enqueueSong(barId, trackId, trackName, artist, albumImage);
        
        // Obtener el precio desde la BD
        Double price = queueService.getSongPrice();

        Map<String, Object> response = new HashMap<>();
        response.put("status", "pending");
        response.put("message", "Canción añadida a la cola. Proceda con el pago.");
        response.put("queueId", queuedSong.getId());
        response.put("price", price);
        response.put("trackId", trackId);
        response.put("barId", barId);

        return response;
    }

    /**
     * Prepara el pago de una canción de la cola usando Stripe
     */
    @PostMapping("/prepay")
    public edu.uclm.es.gramola.model.StripeTransaction prepaySong(@RequestBody Map<String, Object> request) {
        Object queueObj = request.get("queueId");
        if (queueObj == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "queueId is required");
        }
        try {
            Double price = queueService.getSongPrice();
            return paymentService.prepay(price);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Error preparando pago: " + e.getMessage());
        }
    }

    /**
     * Confirma el pago de una canción y la marca como "paid"
     */
    @PostMapping("/confirm-payment")
    public Map<String, Object> confirmSongPayment(@RequestBody Map<String, Object> request) {
        Object queueObj = request.get("queueId");
        String paymentIntentId = (String) request.get("paymentIntentId");
        if (queueObj == null || paymentIntentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "queueId y paymentIntentId son requeridos");
        }

        Long queueId = Long.valueOf(queueObj.toString());
        try {
            // Verificar pago en Stripe y marcar en BD
            QueuedSong song = queueService.markAsPaid(queueId, paymentIntentId);

            // Añadir la canción pagada a la cola de Spotify automáticamente
            // Obtener el usuario/bar y su token
            User user = userDao.findByBar(song.getBarId());
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bar not found");
            }
            String spotifyToken = user.getSpotifyToken();
            if (spotifyToken == null || spotifyToken.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bar owner has no Spotify token");
            }

            // Buscar el dispositivo activo
            String devicesUrl = "https://api.spotify.com/v1/me/player/devices";
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + spotifyToken);
            RestTemplate restTemplate = new RestTemplate();
            String deviceId = null;
            try {
                java.util.Map devicesResponse = restTemplate.getForObject(devicesUrl, java.util.Map.class);
                if (devicesResponse != null && devicesResponse.containsKey("devices")) {
                    java.util.List devices = (java.util.List) devicesResponse.get("devices");
                    if (!devices.isEmpty()) {
                        for (Object d : devices) {
                            java.util.Map dev = (java.util.Map) d;
                            if (Boolean.TRUE.equals(dev.get("is_active"))) {
                                deviceId = (String) dev.get("id");
                                break;
                            }
                        }
                        if (deviceId == null) {
                            java.util.Map firstDevice = (java.util.Map) devices.get(0);
                            deviceId = (String) firstDevice.get("id");
                        }
                    }
                }
            } catch (Exception e) {
                // Si no hay dispositivo, no se puede añadir a la cola
            }
            if (deviceId != null) {
                String queueUrl = "https://api.spotify.com/v1/me/player/queue?uri=spotify:track:" + song.getTrackId() + "&device_id=" + deviceId;
                HttpEntity<String> queueEntity = new HttpEntity<>(null, headers);
                try {
                    restTemplate.postForObject(queueUrl, queueEntity, String.class);
                } catch (Exception e) {
                    // Si falla, solo se marca como pagada pero no se añade a la cola
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("status", "paid");
            response.put("queueId", queueId);
            return response;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Error confirmando pago: " + e.getMessage());
        }
    }

    /**
     * Devuelve la cola completa del bar (ordenada por fecha)
     */
    @GetMapping("/queue")
    public Map<String, Object> getQueue(@RequestParam String barId) {
        if (barId == null || barId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "barId is required");
        }

        User user = userDao.findByBar(barId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bar not found");
        }

        Map<String, Object> response = new HashMap<>();
        response.put("items", queueService.getQueueByBar(barId));
        return response;
    }

        /**
         * Reproduce la siguiente canción pagada en la cola del bar usando Spotify
         */
        @PostMapping("/play-next")
        public Map<String, Object> playNext(@RequestBody Map<String, Object> request) {
            String barId = (String) request.get("barId");
            String deviceId = (String) request.get("deviceId");
            if (barId == null || deviceId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "barId y deviceId son requeridos");
            }

            User user = userDao.findByBar(barId);
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bar not found");
            }
            String spotifyToken = user.getSpotifyToken();
            if (spotifyToken == null || spotifyToken.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bar owner has no Spotify token");
            }

            // Obtener la siguiente canción pagada
            QueuedSong nextSong = queueService.getNextToPlay(barId);
            if (nextSong == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay canciones pagadas en la cola");
            }

            // Usar el endpoint de cola de Spotify
            String trackUri = "spotify:track:" + nextSong.getTrackId();
            String spotifyQueueUrl = "https://api.spotify.com/v1/me/player/queue?uri=" + trackUri;
            if (deviceId != null && !deviceId.isEmpty()) {
                spotifyQueueUrl += "&device_id=" + deviceId;
            }

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + spotifyToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            RestTemplate restTemplate = new RestTemplate();

            try {
                restTemplate.postForEntity(spotifyQueueUrl, entity, String.class);
                // Marcar como "queued" en BD
                queueService.updateStatus(nextSong.getId(), "queued");
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error al encolar en Spotify: " + e.getMessage());
            }

            Map<String, Object> response = new HashMap<>();
            response.put("status", "queued");
            response.put("trackId", nextSong.getTrackId());
            response.put("trackName", nextSong.getTrackName());
            response.put("artist", nextSong.getArtist());
            return response;
        }

    /**
     * Búsqueda interna en Spotify API
     */
    private Map<String, Object> searchSpotify(String spotifyToken, String title, String artist) {
        try {
            // Construir query
            StringBuilder query = new StringBuilder();
            if (title != null && !title.isEmpty()) {
                query.append("track:").append(title).append(" ");
            }
            if (artist != null && !artist.isEmpty()) {
                query.append("artist:").append(artist);
            }

            String q = query.toString().trim();
            if (q.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title or artist is required");
            }

            // URL de búsqueda Spotify
            String encodedQuery = java.net.URLEncoder.encode(q, "UTF-8");
            String spotifySearchUrl = "https://api.spotify.com/v1/search?q=" + 
                encodedQuery + 
                "&type=track&limit=20";

            // Headers con token
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + spotifyToken);
            headers.set("Content-Type", "application/json");

            // Request a Spotify
            RestTemplate restTemplate = new RestTemplate();
            HttpEntity<String> entity = new HttpEntity<>(headers);

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.exchange(spotifySearchUrl, 
                org.springframework.http.HttpMethod.GET, entity, Map.class).getBody();
            return response;

        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, 
                "Error searching Spotify: " + e.getMessage());
        }
    }
}
