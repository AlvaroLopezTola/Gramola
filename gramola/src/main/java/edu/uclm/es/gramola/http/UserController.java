
 package edu.uclm.es.gramola.http;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.es.gramola.model.User;
import edu.uclm.es.gramola.services.UserService;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("users")

public class UserController {
        // Endpoint para solicitar el reseteo de contraseña
        @CrossOrigin(origins = "http://127.0.0.1:4200")
        @PostMapping("/reset-password")
        public void resetPassword(@RequestBody Map<String, String> body) {// Obtener datos del cuerpo de la petición
            String email = body.get("email");
            String token = body.get("token");
            String newPassword = body.get("newPassword");
            if (email == null || token == null || newPassword == null || newPassword.length() < 8) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos inválidos");
            }
            boolean ok = service.resetPassword(email, token, newPassword);
            if (!ok) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token inválido o expirado");
            }
        }

        @CrossOrigin(origins = "http://127.0.0.1:4200")
        @PostMapping("/forgot-password")
        public void forgotPassword(@RequestBody Map<String, String> body) {
            String email = body.get("email");
            if (email == null || email.trim().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email es requerido");
            }
            // Buscar usuario
            User user = service.findByEmail(email);
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe usuario con ese email");
            }
            // Generar token de recuperación y enviarlo por email
            String token = java.util.UUID.randomUUID().toString();
            service.savePasswordResetToken(email, token);
            String resetLink = "http://127.0.0.1:4200/reset-password?token=" + token + "&email=" + email;
            String subject = "Gramola - Recuperación de contraseña";
            String content = "<h2>Recuperación de contraseña</h2>"
                + "<p>Haz clic en el siguiente enlace para restablecer tu contraseña:</p>"
                + "<a href='" + resetLink + "'>Restablecer contraseña</a>";
            service.sendEmail(email, subject, content);
        }
    @CrossOrigin(origins = "http://127.0.0.1:4200")
    @PostMapping("/prepaySubscription")
    public Map<String, Object> prepaySubscription(@RequestBody Map<String, String> body) {
        String subscriptionType = body.get("subscriptionType");
        if (subscriptionType == null || subscriptionType.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Subscription type is required");
        }
        // Obtener el precio desde la base de datos
        edu.uclm.es.gramola.model.Price price = service.getSubscriptionPrice(subscriptionType);
        Double subscriptionAmount = price.getAmount();
        try {
            edu.uclm.es.gramola.model.StripeTransaction transaction = service.createSubscriptionPaymentIntent(subscriptionAmount);
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("transactionId", transaction.getId());
            response.put("paymentIntent", transaction.getData());
            return response;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Error creando PaymentIntent: " + e.getMessage());
        }
    }
  @Autowired
  private UserService service;

    @CrossOrigin(origins = "http://127.0.0.1:4200")
    @PostMapping("/register")
    public void register(@RequestBody Map<String, String> body) {
        String bar = body.get("bar");
        String email = body.get("email");
        String pwd1 = body.get("pwd1");
        String pwd2 = body.get("pwd2");
        String clientId = body.get("clientId");
        String clientSecret = body.get("clientSecret");
        String subscriptionType = body.get("subscriptionType");

        if (!pwd1.equals(pwd2)){
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Passwords do not match");
        }
        if(pwd1.length()<8){
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Password must be at least 8 characters");
        }
        if (!email.contains("@") || !email.contains(".")){
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Email not valid");
        }
        if (bar == null || bar.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Bar name is required");
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Spotify Client ID is required");
        }
        if (clientSecret == null || clientSecret.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Spotify Client Secret is required");
        }
        if (subscriptionType == null || subscriptionType.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Subscription type is required");
        }

        this.service.register(bar, email, pwd1, clientId, clientSecret, subscriptionType);
    }
    
    @CrossOrigin(origins = {"http://127.0.0.1:4200", "http://localhost:4200"}, allowCredentials = "true")
    @PostMapping("/login")
    public Map<String, String> login(@RequestBody Map<String, String> body, jakarta.servlet.http.HttpSession session){
        String email = body.get("email");
        String pwd = body.get("pwd");
        User user = this.service.login(email, pwd);
        // Guardar email en sesión para siguientes pasos (OAuth con Spotify)
        session.setAttribute("userEmail", email);
        //devuelve el clientId y el nombre del bar
        Map<String, String> response = new java.util.HashMap<>();
        response.put("clientId", user.getClientId());
        response.put("bar", user.getBar());
        return response;
    }

    @DeleteMapping("/delete")
    public void delete(@RequestParam String email) {
        this.service.delete(email);
    }
    
    @GetMapping("/confirmToken/{email}")
    public void confirmToken(@PathVariable String email, @RequestParam String token, HttpServletResponse response, jakarta.servlet.http.HttpSession session) throws java.io.IOException {
        this.service.confirmToken(email, token);
        // Guardar el email en la sesión para usarlo después del pago
        session.setAttribute("userEmail", email);
        // Redirigir a la página de pago tras confirmar (incluir token en URL como indica el documento)
    response.sendRedirect("http://127.0.0.1:4200/payment?token=" + token);
    }

    


}
