import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { PaymentService } from '../payment-service';
import { Router } from '@angular/router';
import { SpotifyService } from '../spotify.service';

declare let Stripe: any

@Component({
  selector: 'app-payment',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './payments.html',
  styleUrl: './payments.css'
})
export class PaymentComponent implements OnInit {
  

  stripe = new Stripe("pk_test_51SIV0iBRFZXcWQ7ifEdYCQsdzqtag2N49Sz8VzLwYzbAK7B4NVYfeNSxQh6MPmZ29OUdWmQp0nygJ9sD4gKMwfNV00cXGPbsRE")
  transactionDetails: any;
  token? : string
  queueId?: number;
  barId?: string;
  isSongPayment: boolean = false;

  constructor(private paymentService: PaymentService, private router : Router, private spoti: SpotifyService) { }

  // Variable para el tipo de suscripción seleccionado
  subscriptionType: string = 'annual'; // valor por defecto

  // Método para obtener el tipo de suscripción seleccionado
  getSubscriptionType(): string {
    return this.subscriptionType;
  }

  ngOnInit(): void {
    const params = this.router.parseUrl(this.router.url).queryParams;
    this.token = params['token'];
    this.queueId = params['queueId'] ? Number(params['queueId']) : undefined;
    this.barId = params['barId'];
    this.isSongPayment = !!this.queueId;
    if (params['subscriptionType']) {
      this.subscriptionType = params['subscriptionType'];
    }
  }

  prepay() {
    if (this.isSongPayment && this.queueId) {
      this.paymentService.prepaySong(this.queueId).subscribe({
        next: (response: any) => {
          const body = response.body;
          this.transactionDetails = typeof body === 'string' ? JSON.parse(body) : body;
          if (!this.transactionDetails || !this.transactionDetails.data || !this.transactionDetails.data.client_secret) {
            alert('No se pudo iniciar el pago: datos de transacción inválidos.');
            return;
          }
          this.showForm();
        },
        error: (error: any) => {
          alert('Error al preparar el pago de la canción: ' + (error.error?.message || error.message || 'Error desconocido'));
        },
      });
    } else {
      // Usar el tipo de suscripción seleccionado
      const subscriptionType = this.getSubscriptionType();
      this.paymentService.prepay(subscriptionType).subscribe({
        next: (response: any) => {
          this.transactionDetails = response.body;
          if (!this.transactionDetails || !this.transactionDetails.data || !this.transactionDetails.data.client_secret) {
            alert('No se pudo iniciar el pago: datos de transacción inválidos.');
            return;
          }
          this.showForm();
        },
        error: (error: any) => {
          alert('Error al preparar el pago: ' + (error.error?.message || error.message || 'Error desconocido'));
        },
      });
    }
    // ...existing code...
  }

  showForm() {
    let elements = this.stripe.elements()
    let style = {
      base: {
        color: "#32325d", fontFamily: 'Arial, sans-serif',
        fontSmoothing: "antialiased", fontSize: "16px",
        "::placeholder": {
          color: "#32325d"
        }
      },
      invalid: {
        fontFamily: 'Arial, sans-serif', color: "#fa755a",
        iconColor: "#fa755a"
      }
    }
    let card = elements.create("card", { style: style })
    card.mount("#card-element")
    card.on("change", function (event: any) {
      document.querySelector("button")!.disabled = event.empty;
      document.querySelector("#card-error")!.textContent =
        event.error ? event.error.message : "";
    });
    let self = this
    let form = document.getElementById("payment-form");
    form!.addEventListener("submit", function (event) {
      event.preventDefault();
      self.payWithCard(card);
    });
    form!.style.display = "block"
  }

  payWithCard(card: any) {
    let self = this;
    this.stripe.confirmCardPayment(this.transactionDetails.data.client_secret, {
      payment_method: {
        card: card
      }
    }).then((response: any) => {
      if (response.error) {
        alert(response.error.message);
      } else {
        if (response.paymentIntent.status === 'succeeded') {
          if (self.isSongPayment && self.queueId) {
            // El cliente solo confirma el pago, el backend gestionará la reproducción
            self.paymentService.confirmSongPayment(self.queueId, response.paymentIntent.id).subscribe({
              next: () => {
                alert('Pago de la canción procesado. Añadida a la cola.');
                if (self.barId) {
                  self.router.navigate([`/gramola-cliente/${self.barId}`]);
                } else {
                  self.router.navigate(["/gramola-cliente"]);
                }
              },
              error: (error: any) => {
                alert('Pago procesado pero error confirmando: ' + (error.error?.message || error.message));
                if (self.barId) {
                  self.router.navigate([`/gramola-cliente/${self.barId}`]);
                } else {
                  self.router.navigate(["/gramola-cliente"]);
                }
              }
            });
          } else {
            self.paymentService.confirm(response, self.transactionDetails.id, self.token!).subscribe({
              next: () => {
                alert('Pago procesado exitosamente!');
                self.router.navigate(["/login"]);
              },
              error: () => {
                alert('Pago procesado, pero hubo un error en la confirmación.');
                self.router.navigate(["/login"]);
              }
            })
          }
        }
      }
    });
  }
}


