import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class SpotifyBarQueueService {
  private baseUrl = 'http://127.0.0.1:8080/spotify';

  constructor(private http: HttpClient) {}

  /**
   * Obtiene la cola real de Spotify de un bar (por nombre, email o clientId)
   */
  getBarSpotifyQueue(barId: string): Observable<any> {
    return this.http.get<any>(`${this.baseUrl}/queue`, { params: { barId } });
  }
}
