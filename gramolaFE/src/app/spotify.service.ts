import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class SpotifyService {
  // URL de autorización de Spotify
  authorizeUrl = 'https://accounts.spotify.com/authorize';
  spotiV1Url = 'https://api.spotify.com/v1';
  // URL de redirección (debe coincidir con la configurada en Spotify Dashboard)
  redirectUrl = 'http://127.0.0.1:4200/callback';
  
  // Scopes (permisos) solicitados a Spotify
  scopes: string[] = [
    "user-read-private", 
    "user-read-email", 
    "playlist-read-private", 
    "playlist-read-collaborative", 
    "user-read-playback-state", 
    "user-modify-playback-state", 
    "user-read-currently-playing", 
    "user-library-read", 
    "user-library-modify", 
    "user-read-recently-played", 
    "user-top-read", 
    "app-remote-control", 
    "streaming"
  ];

  clientId: string = '';
  // Access token de Spotify: lo mantenemos en memoria y también en sessionStorage
  public spotiToken: string | null = sessionStorage.getItem('spotiToken');

  constructor(private http: HttpClient) {}

  // Helpers para gestionar el token de forma centralizada
  public setToken(token: string) {
    this.spotiToken = token;
    sessionStorage.setItem('spotiToken', token);
  }

  public getStoredToken(): string | null {
    return this.spotiToken ?? sessionStorage.getItem('spotiToken');
  }

  private authHeaders(): HttpHeaders {
    const token = this.getStoredToken();
    if (!token) {
      throw new Error('Falta token de Spotify');
    }
    return new HttpHeaders({ Authorization: `Bearer ${token}` });
  }

  // Genera una cadena aleatoria para el parámetro state
  private generateString(length: number = 32): string {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
    let result = '';
    for (let i = 0; i < length; i++) {
      result += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return result;
  }

  // Inicia el flujo OAuth 2.0 (Flujo 1: Solicitud de permisos)
  getToken(): void {
    const state = this.generateString();
    const cid = this.clientId || sessionStorage.getItem("clientId") || '';
    if (!cid) {
      console.error('[OAuth] Falta clientId; no se puede iniciar el flujo');
      alert('No se puede iniciar autenticación: falta clientId');
      return;
    }

    let params = "response_type=code";
    params += `&client_id=${cid}`;
    params += `&scope=${encodeURIComponent(this.scopes.join(" "))}`;
  // redirect_uri sin codificar (como antes) para evitar problemas
  params += `&redirect_uri=${this.redirectUrl}`;
    // Forzar mostrar pantalla de login/consentimiento de Spotify
    params += `&show_dialog=true`;
    params += `&state=${state}`;

    sessionStorage.setItem("oauth_state", state);
    const url = this.authorizeUrl + "?" + params;
    window.location.href = url;
  }

  // ---------------------- Player / Devices ----------------------
  // Obtiene los dispositivos disponibles del usuario desde Spotify
  getDevices(): Observable<any> {
    const headers = this.authHeaders();
    const url = `${this.spotiV1Url}/me/player/devices`;
    return this.http.get<any>(url, { headers });
  }

  // Playlists del usuario
  getPlaylists(): Observable<any> {
    const headers = this.authHeaders();
    const url = `${this.spotiV1Url}/me/playlists`;
    return this.http.get<any>(url, { headers });
  }

  // Estado actual del reproductor (incluye contexto/playlist)
  getCurrentPlayback(): Observable<any> {
    const headers = this.authHeaders();
    const url = `${this.spotiV1Url}/me/player`;
    return this.http.get<any>(url, { headers });
  }

  // Cola de reproducción
  getQueue(): Observable<any> {
    const headers = this.authHeaders();
    const url = `${this.spotiV1Url}/me/player/queue`;
    return this.http.get<any>(url, { headers });
  }

  // Búsqueda de canciones por título y artista
  searchTracks(title: string, artist: string): Observable<any> {
    const headers = this.authHeaders();
    const parts = [] as string[];
    if (title) parts.push(`track:${title}`);
    if (artist) parts.push(`artist:${artist}`);
    const query = parts.join(' ');
    const params = new HttpParams()
      .set('q', query)
      .set('type', 'track')
      .set('limit', 20);
    const url = `${this.spotiV1Url}/search`;
    return this.http.get<any>(url, { headers, params });
  }
}
