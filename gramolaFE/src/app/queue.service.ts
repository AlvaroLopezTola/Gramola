  import { Injectable } from '@angular/core';
  import { HttpClient } from '@angular/common/http';
  import { Observable } from 'rxjs';

  @Injectable({
    providedIn: 'root'
  })
  export class QueueService {
    private baseUrl = 'http://127.0.0.1:8080/songs';

    constructor(private http: HttpClient) {}

    /**
     * Busca canciones en Spotify mediante el backend
     */
    searchSongs(barId: string, title: string, artist: string): Observable<any> {
      const body = {
        barId: barId,
        title: title,
        artist: artist
      };
      return this.http.post<any>(`${this.baseUrl}/search`, body);
    }

    /**
     * Añade una canción a la cola (estado pending)
     */
    enqueueSong(barId: string, trackId: string, trackName: string, artist: string, albumImage: string): Observable<any> {
      const body = {
        barId: barId,
        trackId: trackId,
        trackName: trackName,
        artist: artist,
        albumImage: albumImage
      };
      return this.http.post<any>(`${this.baseUrl}/enqueue`, body);
    }

    /**
     * Obtiene la cola de un bar
     */
    getQueue(barId: string): Observable<any> {
      return this.http.get<any>(`${this.baseUrl}/queue`, { params: { barId } });
    }

    /**
     * Simula el pago marcando la canción como "paid"
     * (Más adelante integrará con PaymentService real)
     */
    confirmPayment(queueId: number): Observable<any> {
      // TODO: Integrar con endpoint de pagos real
      // Por ahora devolvemos un observable simulado
      return new Observable(observer => {
        setTimeout(() => {
          observer.next({ status: 'paid', queueId: queueId });
          observer.complete();
        }, 500);
      });
    }
  }
