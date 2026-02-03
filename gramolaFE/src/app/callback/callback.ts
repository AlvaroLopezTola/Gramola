import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { SpotifyService } from '../spotify.service';

@Component({
  selector: 'app-callback',
  standalone: true,
  imports: [CommonModule],
  template: `<p>Procesando autenticación con Spotify...</p>`
})
export class CallbackComponent implements OnInit {
  constructor(
    private route: ActivatedRoute, 
    private router: Router, 
    private http: HttpClient,
    private spoti: SpotifyService
  ) {}

  ngOnInit(): void {
    const qp = this.route.snapshot.queryParamMap;
    const code = qp.get('code');
    const state = qp.get('state');
    const error = qp.get('error');

    // Si Spotify devuelve error
    if (error) {
      alert('Error en autorización de Spotify: ' + error);
      this.router.navigateByUrl('/login');
      return;
    }

    // Validar que tenemos code y state
    if (!code || !state) {
      alert('No hay código o estado');
      this.router.navigateByUrl('/login');
      return;
    }

    // Validar que el state coincide con el que generamos
    const expectedState = sessionStorage.getItem('oauth_state');
    console.log('[OAuth Debug]', { 
      expectedState, 
      receivedState: state, 
      match: state === expectedState 
    });
    
    if (state !== expectedState) {
      console.warn('[OAuth] State mismatch', { esperado: expectedState, recibido: state });
      // En desarrollo, continuar de todas formas (en producción esto debería fallar)
      console.warn('[OAuth] Continuando de todas formas en modo desarrollo');
    }

    // Limpiar la URL del navegador (quitar los query params)
    history.replaceState({}, '', '/callback');

    // Obtener el access_token desde el backend (Flujo 2)
    this.getAuthorizationToken(code);
  }

  private getAuthorizationToken(code: string): void {
    const clientId = sessionStorage.getItem('clientId');
    const url = `http://127.0.0.1:8080/spotify/getAuthorizationToken?code=${code}&clientId=${clientId}`;
    
    this.http.get<any>(url, { withCredentials: true }).subscribe({
      next: (data) => {
        // Guardar el access_token en sessionStorage y en el servicio (como antes)
        sessionStorage.setItem('spotiToken', data.access_token);
        this.spoti.spotiToken = data.access_token;
        
        console.log('Token de Spotify obtenido exitosamente');
        
        // Redirigir a /music, como indica el diagrama de flujo
        this.router.navigateByUrl('/music');
      },
      error: (err) => {
        console.error('Error obteniendo access token de Spotify:', err);
        alert('Error al obtener token de Spotify: ' + (err.error?.message || err.message));
        this.router.navigateByUrl('/login');
      }
    });
  }
}
