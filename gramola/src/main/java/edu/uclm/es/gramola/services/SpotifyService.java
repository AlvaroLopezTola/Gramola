
package edu.uclm.es.gramola.services;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import edu.uclm.es.gramola.dao.UserDao;
import edu.uclm.es.gramola.model.SpotiToken;
import edu.uclm.es.gramola.model.User;

@Service
public class SpotifyService {
    /**
     * Obtiene la cola real de Spotify para un bar dado su clientId o email
     */
    public Map<String, Object> getSpotifyQueue(String barId) {
        // Buscar usuario por nombre de bar, clientId o email
        User user = userDao.findByBar(barId);
        if (user == null) {
            user = userDao.findFirstByClientId(barId);
        }
        if (user == null) {
            user = userDao.findById(barId).orElse(null);
        }
        if (user == null || user.getSpotifyToken() == null) {
            throw new RuntimeException("No se encontró el bar o no tiene token de Spotify");
        }
        String accessToken = user.getSpotifyToken();
        System.out.println("[DEBUG] Token usado para bar '" + barId + "': " + accessToken);
        String url = "https://api.spotify.com/v1/me/player/queue";
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + accessToken);
        RestTemplate restTemplate = new RestTemplate();
        HttpEntity<String> entity = new HttpEntity<>(headers);
        try {
            Map result = restTemplate.exchange(url, org.springframework.http.HttpMethod.GET, entity, Map.class).getBody();
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Error obteniendo la cola de Spotify: " + e.getMessage(), e);
        }
    }

    private static final String TOKEN_URL = "https://accounts.spotify.com/api/token";
    private static final String REDIRECT_URI = "http://127.0.0.1:4200/callback";

    @Autowired
    private UserDao userDao;

    /**
     * Flujo 2 de OAuth 2.0: Intercambiar el código de autorización por tokens
     * Versión usando clientId directamente (desde el frontend)
     * 
     * @param code El código de autorización recibido de Spotify
     * @param clientId El client ID del bar
     * @return Map con access_token, refresh_token, expires_in, etc.
     */
    public Map<String, Object> getAuthorizationToken(String code, String clientId) {
        // Buscar el usuario por clientId para obtener el clientSecret
        User user = userDao.findAll().stream()
            .filter(u -> clientId.equals(u.getClientId()))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado para clientId: " + clientId));
        
        String clientSecret = user.getClientSecret();

        // Construir petición x-www-form-urlencoded según especificación OAuth 2.0
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", REDIRECT_URI);

        // Construir encabezado con Basic Auth (clientId:clientSecret en Base64)
        String creds = clientId + ":" + clientSecret;
        String basic = java.util.Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.add(HttpHeaders.AUTHORIZATION, "Basic " + basic);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);

        // Llamar a Spotify para intercambiar el código por tokens
        RestTemplate rt = new RestTemplate();
        @SuppressWarnings("unchecked")
        Map<String, Object> response = rt.postForObject(TOKEN_URL, request, Map.class);
        if (response == null) {
            response = new HashMap<>();
        }
        // Guardar el token en el usuario (opcional)
        // user.setSpotiSimpleToken(response);
        // userDao.save(user);
        return response;
    }

    /**
     * Flujo 2 de OAuth 2.0: Intercambiar el código de autorización por tokens
     * Versión usando email (desde la sesión)
     * 
     * @param email El email del usuario (bar)
     * @param code El código de autorización recibido de Spotify
     * @return Map con access_token, refresh_token, expires_in, etc.
     */
    public Map<String, Object> exchangeCodeForToken(String email, String code) {
        // Obtener las credenciales del bar desde la BD
        User user = userDao.findById(email).orElse(null);
        if (user == null) {
            throw new RuntimeException("Usuario no encontrado: " + email);
        }
        
        String clientId = user.getClientId();
        String clientSecret = user.getClientSecret();

        // Construir petición x-www-form-urlencoded según especificación OAuth 2.0
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", REDIRECT_URI);

        // Construir encabezado con Basic Auth (clientId:clientSecret en Base64)
        String creds = clientId + ":" + clientSecret;
        String basic = java.util.Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.add(HttpHeaders.AUTHORIZATION, "Basic " + basic);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);

        // Llamar a Spotify para intercambiar el código por tokens
    RestTemplate rt = new RestTemplate();
    @SuppressWarnings("unchecked")
    Map<String, Object> response = rt.postForObject(TOKEN_URL, request, Map.class);
        
        if (response == null) {
            response = new HashMap<>();
        }
        
        return response;
    }

    /**
     * Implementación alternativa (similar a la del profesor) usando RestClient y
     * devolviendo un DTO tipado en lugar de Map.
     */
    public SpotiToken getAuthorizationTokenTyped(String code, String clientId) {
        User user = userDao.findAll().stream()
            .filter(u -> clientId.equals(u.getClientId()))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado para clientId: " + clientId));
        String clientSecret = user.getClientSecret();

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("grant_type", "authorization_code");
        form.add("redirect_uri", REDIRECT_URI);

        // Basic Auth header
        String creds = clientId + ":" + clientSecret;
        String basic = java.util.Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));
        String headerValue = "Basic " + basic;

        RestClient restClient = RestClient.create();
        SpotiToken token = restClient.post()
            .uri(TOKEN_URL)
            .header(HttpHeaders.AUTHORIZATION, headerValue)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(SpotiToken.class);

        // (Opcional) guardar info en usuario
        // user.setSpotiSimpleToken(token); // si hubiera campo apropiado
        // userDao.save(user);

        return token;
    }
}

