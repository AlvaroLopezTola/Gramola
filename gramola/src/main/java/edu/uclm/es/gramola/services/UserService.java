   
package edu.uclm.es.gramola.services;
 import org.springframework.mail.javamail.JavaMailSender;
    import org.springframework.mail.javamail.MimeMessageHelper;
    import jakarta.mail.MessagingException;
    import jakarta.mail.internet.MimeMessage;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.es.gramola.model.User;
import edu.uclm.es.gramola.model.Token;
import edu.uclm.es.gramola.model.StripeTransaction;
import edu.uclm.es.gramola.dao.UserDao;
import edu.uclm.es.gramola.dao.TokenDao;
import edu.uclm.es.gramola.dao.StripeTransactionDao;
import edu.uclm.es.gramola.dao.PriceDao;
import edu.uclm.es.gramola.model.Price;
import com.stripe.exception.StripeException;

@Service

public class UserService {

    @Autowired
    private JavaMailSender mailSender;

            // Recuperar usuario por email
            public User findByEmail(String email) {
                return userDao.findById(email).orElse(null);
            }

            // Guardar token de recuperación (usamos el campo clientSecret para simplificar, en real usar campo propio)
            public void savePasswordResetToken(String email, String token) {
                User user = findByEmail(email);
                if (user != null) {
                    user.setClientSecret(token); // Solo para demo, en real usar campo específico
                    userDao.save(user);
                }
            }

            // Validar token y actualizar contraseña
            public boolean resetPassword(String email, String token, String newPassword) {
                User user = findByEmail(email);
                if (user != null && user.getClientSecret() != null && user.getClientSecret().equals(token)) {
                    user.setPwd(newPassword);
                    user.setClientSecret(null); // Invalida el token
                    userDao.save(user);
                    return true;
                }
                return false;
            }
        public Price getSubscriptionPrice(String subscriptionType) {
            return priceDao.findById(subscriptionType)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription price not configured"));
        }

        public StripeTransaction createSubscriptionPaymentIntent(Double amount) throws StripeException {
            return paymentService.prepay(amount);
        }

        public void registerWithPayment(String bar, String email, String pwd, String clientId, String clientSecret, String subscriptionType, String paymentIntentId) {
            // Confirmar el pago en Stripe
            paymentService.confirmSong(paymentIntentId);
            // ...registro igual que antes...
            User user = new User();
            user.setBar(bar);
            user.setEmail(email);
            user.setPwd(pwd);
            user.setClientId(clientId);
            user.setClientSecret(clientSecret);
            // user.setSubscriptionType(subscriptionType);
            Token token = new Token();
            user.setCreationToken(token);
            userDao.save(user);
            String confirmationLink = "http://127.0.0.1:8080/users/confirmToken/" + email + "?token=" + token.getId();
            System.out.println("[SIMULACIÓN EMAIL] Enlace de confirmación: " + confirmationLink);
        }
    @Autowired
    private UserDao userDao;
    @Autowired
    private TokenDao tokenDao;
    @Autowired
    private StripeTransactionDao stripeTransactionDao;
    @Autowired
    private PriceDao priceDao;
    @Autowired
    private PaymentService paymentService;

    public void register(String bar, String email, String pwd, String clientId, String clientSecret, String subscriptionType) {
        Optional<User> optUser = userDao.findById(email);
        if(optUser.isPresent()) {
            User existingUser = optUser.get();
            Token existingToken = existingUser.getCreationToken();
            if (!existingToken.isUsed()) {
                System.out.println("[REGISTRO] Usuario existe pero no confirmó. Borrando cuenta antigua...");
                userDao.delete(existingUser);
            } else {
                boolean hasPaid = hasCompletedPayment(email);
                if (!hasPaid) {
                    System.out.println("[REGISTRO] Usuario confirmó pero no pagó. Borrando cuenta antigua...");
                    userDao.delete(existingUser);
                } else {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "User already exists and has completed registration");
                }
            }
        }
        User user = new User();
        user.setBar(bar);
        user.setEmail(email);
        user.setPwd(pwd);
        user.setClientId(clientId);
        user.setClientSecret(clientSecret);
        user.setSubscriptionType(subscriptionType);
        Token token = new Token();
        user.setCreationToken(token);
        userDao.save(user);
        String confirmationLink = "http://127.0.0.1:8080/users/confirmToken/" + email + "?token=" + token.getId();
        String subject = "Bienvenido a Gramola - Confirma tu cuenta";
        String content = "<h2>Bienvenido a Gramola</h2>"
            + "<p>Gracias por registrarte. Haz clic en el siguiente enlace para confirmar tu cuenta y proceder al pago:</p>"
            + "<a href='" + confirmationLink + "'>Confirmar cuenta y pagar</a>";
        sendEmail(email, subject, content);
    }

    public void sendEmail(String to, String subject, String htmlContent) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new RuntimeException("Error enviando correo: " + e.getMessage(), e);
        }
    }
    
    
    private boolean hasCompletedPayment(String email) {
        // Verificar si existe una transacción de Stripe asociada a este email
        try {
            StripeTransaction transaction = stripeTransactionDao.findByEmail(email);
            return transaction != null;
        } catch (Exception e) {
            return false;
        }
    }
    public User login(String email, String pwd) {
        pwd = User.encryptPassword(pwd);
        User user = this.userDao.findByEmailAndPwd(email, pwd);
        if (user == null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bad email or password");
        Token token = user.getCreationToken();
        if (!token.isUsed())
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Account not confirmed");
        return user;
    }
    public void delete(String email) {
        this.userDao.deleteById(email);
    }
    public void confirmToken(String email, String token) {
        Optional<User> optUser = userDao.findById(email);
        if (optUser.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        User user = optUser.get();
        Token userToken = user.getCreationToken();
        if(!userToken.getId().equals(token))
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Invalid token");

        if (userToken.getCreationTime() < System.currentTimeMillis() - 180000)
            throw new ResponseStatusException(HttpStatus.GONE, "Token expired");

        if(userToken.isUsed())
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Token already used");

        userToken.use();
        // Guardar el token validado en BD
        tokenDao.save(userToken);
        userDao.save(user);
        System.out.println("Token confirmado y validado para usuario: " + email);
    }

    
       
       
    

}

