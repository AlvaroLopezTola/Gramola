package edu.uclm.es.gramola.model;

/**
 * DTO para mapear la respuesta de Spotify al intercambiar el código por token.
 * Mantiene los nombres de campos tal y como los devuelve Spotify para evitar
 * tener que usar anotaciones de mapeo.
 */
public class SpotiToken {
    public String access_token;
    public String token_type;
    public int expires_in;
    public String refresh_token;
    public String scope;

    public String getAccess_token() { return access_token; }
    public void setAccess_token(String access_token) { this.access_token = access_token; }

    public String getToken_type() { return token_type; }
    public void setToken_type(String token_type) { this.token_type = token_type; }

    public int getExpires_in() { return expires_in; }
    public void setExpires_in(int expires_in) { this.expires_in = expires_in; }

    public String getRefresh_token() { return refresh_token; }
    public void setRefresh_token(String refresh_token) { this.refresh_token = refresh_token; }

    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }
}
