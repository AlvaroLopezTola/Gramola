package edu.uclm.es.gramola.http;

import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import edu.uclm.es.gramola.model.SpotiToken;
import edu.uclm.es.gramola.model.User;
import edu.uclm.es.gramola.services.SpotifyService;
import edu.uclm.es.gramola.dao.UserDao;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("spotify")
// Permite la comunicación con el frontend en Angular y el uso de sesiones (cookies)
@CrossOrigin(origins = {"http://localhost:4200", "http://127.0.0.1:4200"}, allowCredentials = "true")
public class SpotifyController {

    @Autowired private SpotifyService spotifyService;
    @Autowired private UserDao userDao;

    /**
     * Obtiene la cola de reproducción actual directamente desde la API de Spotify
     * @param barId Identificador del bar para localizar su token
     */
    @GetMapping("/queue")
    public Map<String, Object> getSpotifyQueue(@RequestParam String barId) {
        try {
            return spotifyService.getSpotifyQueue(barId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Intercambia el 'code' temporal de Spotify por tokens de acceso permanentes.
     * Es el paso crítico del flujo OAuth2.
     */
    @GetMapping("/getAuthorizationToken")
    public Map<String, Object> getAuthorizationToken(
            @RequestParam String code, 
            @RequestParam String clientId,
            HttpSession session) {
        
        if (code == null || code.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código faltante");
        
        try {
            // 1. Pide a Spotify los tokens (access_token y refresh_token) usando el código recibido
            Map<String, Object> tokens = spotifyService.getAuthorizationToken(code, clientId);

            // 2. Guarda los tokens en la sesión web para uso inmediato
            session.setAttribute("spotifyTokens", tokens);

            String accessToken = (String) tokens.get("access_token");
            if (accessToken != null) {
                // 3. Persistencia: Busca al usuario (prioriza sesión, luego clientId) para guardar el token en BD
                String email = (String) session.getAttribute("userEmail");
                User user = (email != null) ? userDao.findById(email).orElse(null) : null;
                
                if (user == null) user = userDao.findFirstByClientId(clientId);
                
                if (user != null) {
                    user.setSpotifyToken(accessToken);
                    userDao.save(user); // Actualiza al dueño del bar con su nuevo token de Spotify
                }
            }
            return tokens;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

   
    @GetMapping("/getAuthorizationTokenTyped")
    public SpotiToken getAuthorizationTokenTyped(
            @RequestParam String code,
            @RequestParam String clientId) {
        return spotifyService.getAuthorizationTokenTyped(code, clientId);
    }

    /**
     * Endpoint alternativo vía POST para el intercambio de tokens.
     * Utilizado para compatibilidad con componentes que prefieren enviar datos en el cuerpo (body).
     */
    @PostMapping("/exchange")
    public Map<String, Object> exchange(@RequestBody Map<String, String> body, HttpSession session) {
        String code = body.get("code");
        String email = (String) session.getAttribute("userEmail");
        
        if (code == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código faltante");
        if (email == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no encontrada");
        
        try {
            // Intercambia código por token y actualiza la base de datos del usuario
            Map<String, Object> tokens = spotifyService.exchangeCodeForToken(email, code);
            String accessToken = (String) tokens.get("access_token");
            
            if (accessToken != null) {
                User user = userDao.findById(email).orElse(null);
                if (user != null) {
                    user.setSpotifyToken(accessToken);
                    userDao.save(user);
                }
            }
            return tokens;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}
