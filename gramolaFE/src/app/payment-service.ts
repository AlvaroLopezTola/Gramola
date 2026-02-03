import { Injectable } from '@angular/core';
import { Observable } from 'rxjs/internal/Observable';
import { HttpClient } from '@angular/common/http';



@Injectable({
  providedIn: 'root'
})
export class PaymentService {
  constructor(private client: HttpClient) { }
  prepay(subscriptionType: string): Observable<any> {
    const body = { subscriptionType };
    return this.client.post('http://127.0.0.1:8080/payments/prepay', body, {
      withCredentials: true,
      observe: 'response',
      headers: {
        'Content-Type': 'application/json'
      }
    });
  }
 confirm(response : any, transactionId : string, token :string) : Observable<any> {
    const confirmData = {
      transactionId: transactionId,
      token: token,
      paymentIntentId: response.paymentIntent?.id
    };
  return this.client.post('http://127.0.0.1:8080/payments/confirm', confirmData, {
      withCredentials: true,
      observe: 'response',
      headers: {
        'Content-Type': 'application/json'
      }
    });
  }

  /**
   * Pago de canciones en cola: crear PaymentIntent
   */
  prepaySong(queueId: number): Observable<any> {
    const body = { queueId };
    return this.client.post('http://127.0.0.1:8080/songs/prepay', body, {
      withCredentials: true,
      observe: 'response'
    });
  }

  /**
   * Pago de canciones en cola: confirmar y marcar como pagada
   */
  confirmSongPayment(queueId: number, paymentIntentId: string): Observable<any> {
    const body = { queueId, paymentIntentId };
    return this.client.post('http://127.0.0.1:8080/songs/confirm-payment', body, {
      withCredentials: true,
      observe: 'response'
    });
  }
  
  


}
    
  

  

  

