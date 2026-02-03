package edu.uclm.es.gramola.model;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;


@Entity

public class User {
   @Id
   private String email;
   private String pwd;
   private String bar;
   private String clientId;
   private String clientSecret;
    private String spotifyToken;
    private String subscriptionType; // 'annual' o 'monthly'
   public String getSubscriptionType() {
       return subscriptionType;
   }

   public void setSubscriptionType(String subscriptionType) {
       this.subscriptionType = subscriptionType;
   }
   
   @OneToOne(cascade = jakarta.persistence.CascadeType.ALL, fetch = FetchType.LAZY)
   @JoinColumn(name = "create_token_id")
   private Token creationToken;
   

    public void setPwd(String password) {
        this.pwd = encryptPassword(password);
    }
    public static String encryptPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();
            
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error al encriptar la contraseña", e);
        }
}

    public void setEmail(String email) {
        this.email = email;
    }

    public Object getPwd() {
        return this.pwd;
    }
    
    public String getEmail() {
        return this.email;
    }
    
    public String getBar() {
        return this.bar;
    }
    
    public void setBar(String bar) {
        this.bar = bar;
    }
    
    public String getClientId() {
        return this.clientId;
    }
    
    public void setClientId(String clientId) {
        this.clientId = clientId;
    }
    
    public String getClientSecret() {
        return this.clientSecret;
    }
    
    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }
    
    public String getSpotifyToken() {
        return this.spotifyToken;
    }
    
    public void setSpotifyToken(String spotifyToken) {
        this.spotifyToken = spotifyToken;
    }
    
    public Token getCreationToken() {
        return this.creationToken;
    }
    
    public void setCreationToken(Token token) {
        this.creationToken = token;
    }
    
    public String getTokenId() {
        return this.creationToken.getId();
    }
}
