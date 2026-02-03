    package edu.uclm.es.gramola.services;

    import org.springframework.beans.factory.annotation.Autowired;
    import org.springframework.stereotype.Service;
    import com.stripe.Stripe;
    import com.stripe.exception.StripeException;
    import com.stripe.param.PaymentIntentCreateParams;
    import edu.uclm.es.gramola.dao.UserDao;
    import edu.uclm.es.gramola.model.StripeTransaction;
    import edu.uclm.es.gramola.dao.StripeTransactionDao;
    import org.json.JSONObject;
    import com.stripe.model.PaymentIntent;

    @Service
    public class PaymentService {

        // Configuración de la clave secreta de Stripe para autenticar peticiones
        static {
            Stripe.apiKey = "AQUI_IRIA_LA_CLAVE";
        }

        @Autowired private StripeTransactionDao dao;
        @Autowired private UserDao userDao;
        @Autowired private edu.uclm.es.gramola.dao.PriceDao priceDao;

        // Busca un usuario por email o lanza error 404 si no existe
        public edu.uclm.es.gramola.model.User getUserByEmail(String email) {
            return userDao.findById(email).orElseThrow(() -> 
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "User not found"));
        }

        // Recupera el precio de una suscripción (ej: Premium) configurado en la BD
        public edu.uclm.es.gramola.model.Price getSubscriptionPrice(String subscriptionType) {
            return priceDao.findById(subscriptionType)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Subscription price not configured"));
        }

        /**
         * PASO 1 (Suscripción): Crea intención de pago fija (10.00€) y guarda rastro en BD
         */
        public StripeTransaction prepay() throws StripeException {
        PaymentIntentCreateParams createParams = new PaymentIntentCreateParams.Builder()
                        .setCurrency("eur")
                        .setAmount(1000L) // Stripe usa céntimos (1000 = 10€)
                        .build();
            PaymentIntent intent = PaymentIntent.create(createParams);
            
            StripeTransaction st = new StripeTransaction();
            st.setData(new JSONObject(intent.toJson())); // Guarda la respuesta completa de Stripe
            return this.dao.save(st);
        }

        /**
         * PASO 1 (Canción): Crea intención de pago con importe dinámico según la canción
         */
        public StripeTransaction prepay(Double amount) throws StripeException {
        long amountInCents = Math.round(amount * 100);
        PaymentIntentCreateParams createParams = new PaymentIntentCreateParams.Builder()
                        .setCurrency("eur")
                        .setAmount(amountInCents)
                        .build();
            PaymentIntent intent = PaymentIntent.create(createParams);
            
            StripeTransaction st = new StripeTransaction();
            st.setData(new JSONObject(intent.toJson()));
            return this.dao.save(st);
        }

        /**
         * PASO 2 (Suscripción): Valida que el pago se completó y vincula al usuario
         */
        public void confirm(String email, String paymentIntentId, StripeTransaction transactionDetails) {
            try {
                // Consulta el estado real en los servidores de Stripe
                PaymentIntent intent = PaymentIntent.retrieve(paymentIntentId);
                if(!intent.getStatus().equals("succeeded")) {
                    throw new RuntimeException("El pago no se ha completado en Stripe");
                }
                
                edu.uclm.es.gramola.model.User user = this.userDao.findById(email).orElse(null);
                if (user == null) throw new RuntimeException("Usuario no encontrado");
                
                // Verificación de seguridad: el usuario debe haber validado su email antes
                if (!user.getCreationToken().isUsed()) {
                    throw new RuntimeException("Cuenta de usuario no activada mediante token");
                }
                
                // Asocia el email a la transacción y persiste la confirmación
                transactionDetails.setEmail(user.getEmail());
                this.dao.save(transactionDetails);
                
            } catch (StripeException e) {
                throw new RuntimeException("Fallo en la comunicación con Stripe: " + e.getMessage());
            }
        }

        /**
         * PASO 2 (Canción): Verificación simple de éxito para pagos individuales
         */
        public void confirmSong(String paymentIntentId) {
            try {
                PaymentIntent intent = PaymentIntent.retrieve(paymentIntentId);
                if(!intent.getStatus().equals("succeeded")) {
                    throw new RuntimeException("Pago de la canción no completado");
                }
            } catch (StripeException e) {
                throw new RuntimeException("Error verificando pago en Stripe: " + e.getMessage());
            }
        }
    }


