package edu.uclm.es.gramola.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import edu.uclm.es.gramola.model.StripeTransaction;
import edu.uclm.es.gramola.services.PaymentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// Indica que esta clase es un controlador que devuelve datos (JSON) directamente
@RestController
// Define la ruta base para todos los endpoints de este controlador: /payments
@RequestMapping("payments")
// Configura el CORS para permitir peticiones desde el servidor de desarrollo de Angular
@CrossOrigin(origins = { "http://127.0.0.1:4200" }, allowCredentials = "true")
public class PaymentsController {

    @Autowired
    private PaymentService service; // Inyecta el servicio que contiene la lógica real de Stripe

    /**
     * PASO 1: Iniciar el proceso de pago.
     * Calcula el precio según el usuario y genera un "Payment Intent" en Stripe.
     */
    @PostMapping("/prepay")
    public StripeTransaction prepay(@RequestBody java.util.Map<String, String> requestBody, HttpSession session) {
        // 1. Verificación: Obtener el email del usuario logueado desde la sesión
        String userEmail = (String) session.getAttribute("userEmail");
        if (userEmail == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No user email in session");
        }

        // 2. Lógica: Buscar el usuario y obtener su tipo de suscripción (ej: Premium, Básica)
        edu.uclm.es.gramola.model.User user = service.getUserByEmail(userEmail);
        String subscriptionType = user.getSubscriptionType();
        
        if (subscriptionType == null || subscriptionType.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subscription type not set for user");
        }

        // 3. Obtener el precio configurado para ese tipo de suscripción desde la base de datos
        edu.uclm.es.gramola.model.Price price = service.getSubscriptionPrice(subscriptionType);
        Double subscriptionAmount = price.getAmount();

        try {
            // 4. Comunicar con StripeService para crear la transacción técnica
            StripeTransaction transactionDetails = this.service.prepay(subscriptionAmount);
            
            // 5. Guardar los detalles en la sesión para validarlos más tarde en la confirmación
            session.setAttribute("transactionDetails", transactionDetails);
            
            return transactionDetails; // Devuelve al cliente el 'client_secret' de Stripe
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * PASO 2: Confirmar que el pago se realizó correctamente en el cliente.
     * Actualiza el estado en el sistema local una vez Stripe ha cobrado.
     */
    @PostMapping("/confirm")
    public void confirm(@RequestBody java.util.Map<String, Object> requestBody, HttpSession session) {
        // 1. Extraer identificadores enviados por el frontal tras el pago exitoso
        String transactionId = (String) requestBody.get("transactionId");
        String paymentIntentId = (String) requestBody.get("paymentIntentId");
        String userEmail = (String) session.getAttribute("userEmail");
        
        if (userEmail == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No user email in session");
        }
        
        // 2. Seguridad: Comparar la transacción enviada con la que guardamos en la sesión en el paso 'prepay'
        StripeTransaction transactionDetails = (StripeTransaction) session.getAttribute("transactionDetails");
        if(transactionDetails == null || !transactionDetails.getId().equals(transactionId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid transaction");
        }
        
        // 3. Finalizar: Registrar el pago en la base de datos y activar la suscripción del usuario
        this.service.confirm(userEmail, paymentIntentId, transactionDetails);
    }
}
