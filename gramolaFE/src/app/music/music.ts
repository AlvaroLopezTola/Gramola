
import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { SpotifyService } from '../spotify.service';
import { QueueService } from '../queue.service';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-music',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './music.html',
  styleUrl: './music.css'
})
export class MusicComponent implements OnInit {
      logout(): void {
        // Limpiar datos de sesión relevantes
        sessionStorage.removeItem('spotiToken');
        sessionStorage.removeItem('clientId');
        sessionStorage.removeItem('barName');
        this.token = null;
        // Redirigir a login
        this.router.navigateByUrl('/login');
      }
    private playbackInterval: any;
    private autoRefreshInterval: any;
  token: string | null = null;
  // Estado del componente
  devices: any[] = [];
  currentDevice: any;
  playlists: any[] = [];
  currentPlaylist: any;
  currentlyPlaying: any;
  queue: any[] = [];
  tracks: any[] = [];

  // Cola de clientes (Gramola)
  barName: string = '';
  clientQueue: any[] = [];
  clientQueueError?: string;

    playNextError?: string;

  title = 'Lost';
  artist = 'LP';

  deviceError?: string;
  playlistError?: string;
  currentPlaylistError?: string;
  songError?: string;

  constructor(
    private spoti: SpotifyService,
    private router: Router,
    private http: HttpClient,
    private queueService: QueueService
  ) {}

  ngOnInit(): void {
    this.token = this.spoti.getStoredToken();
    if (!this.token) {
      this.router.navigateByUrl('/login');
      return;
    }
    this.barName = sessionStorage.getItem('barName') || '';
    this.getDevices();
    this.getPlaylists();
    this.getCurrentPlayList();
    this.getQueue();
    if (this.barName) {
      this.loadClientQueue();
    }
    this.startPlaybackPolling();
    this.startAutoRefresh();
  }

  ngOnDestroy(): void {
    if (this.playbackInterval) {
      clearInterval(this.playbackInterval);
    }
    if (this.autoRefreshInterval) {
      clearInterval(this.autoRefreshInterval);
    }
  }

  startAutoRefresh(): void {
    this.autoRefreshInterval = setInterval(() => {
      this.getDevices();
      this.getPlaylists();
      this.getCurrentPlayList();
      this.getQueue();
      if (this.barName) {
        this.loadClientQueue();
      }
    }, 5000); // refresco cada 5 segundos
  }

  startPlaybackPolling(): void {
    this.playbackInterval = setInterval(() => {
      this.spoti.getCurrentPlayback().subscribe({
        next: (result) => {
          const paidQueue = this.clientQueue.filter((s: any) => s.status === 'paid');
          const firstPaid = paidQueue[0];
          // Si hay pagadas y la que suena no es la primera pagada, lanzar la pagada
          if (paidQueue.length > 0) {
            const currentTrackId = result?.item?.id || result?.item?.track?.id;
            if (!currentTrackId || currentTrackId !== firstPaid.trackId) {
              this.playNextClientSong();
              return;
            }
          }
          // Si no hay nada sonando y hay pagadas, reproducir siguiente pagada
          if (!result?.item && paidQueue.length > 0) {
            this.playNextClientSong();
            return;
          }
          if (result?.item) {
            const progress = result.progress_ms;
            const duration = result.item.duration_ms;
            // Si la canción ya terminó y hay pagadas, reproducir siguiente pagada
            if (progress >= duration && paidQueue.length > 0) {
              this.playNextClientSong();
              return;
            }
            // Si está a punto de terminar (menos de 2s) y hay pagadas, reproducir siguiente pagada
            if (progress >= duration - 2000 && paidQueue.length > 0) {
              this.playNextClientSong();
              return;
            }
          }
          // Si no hay pagadas, no hacer nada: la playlist sigue
        },
        error: () => {}
      });
    }, 2000); // Polling más frecuente para mayor precisión
  }

  loadClientQueue(): void {
    this.clientQueueError = undefined;
    if (!this.barName) {
      this.clientQueueError = 'No se encontró el nombre del bar';
      return;
    }
    this.queueService.getQueue(this.barName).subscribe({
      next: (res) => {
        this.clientQueue = res?.items ?? [];
      },
      error: (err) => {
        this.clientQueueError = err?.error?.message || err.message || 'Error cargando cola de clientes';
      }
    });
  }

  playNextClientSong(): void {
    this.playNextError = undefined;
    if (!this.barName || !this.currentDevice?.id) {
      this.playNextError = 'Bar o dispositivo no disponible';
      return;
    }
    this.http.post<any>('http://127.0.0.1:8080/songs/play-next', {
      barId: this.barName,
      deviceId: this.currentDevice.id
    }).subscribe({
      next: (res) => {
        this.loadClientQueue();
      },
      error: (err) => {
        this.playNextError = err?.error?.message || err.message || 'Error al reproducir la siguiente pagada';
      }
    });
  }

  private resetErrors() {
    this.deviceError = undefined;
    this.playlistError = undefined;
    this.currentPlaylistError = undefined;
    this.songError = undefined;
  }

  getDevices(): void {
    this.resetErrors();
    this.spoti.getDevices().subscribe({
      next: (result) => {
        this.devices = result.devices ?? [];
        this.currentDevice = this.devices.find((d: any) => d.is_active);
        if (this.currentDevice && this.currentDevice.id) {
          sessionStorage.setItem('deviceId', this.currentDevice.id);
        }
        if (!this.currentDevice) {
          this.deviceError = 'No hay ningún dispositivo conectado';
        }
      },
      error: (err) => {
        this.deviceError = err?.error?.message || err.message || 'Error cargando dispositivos';
      }
    });
  }

  getPlaylists(): void {
    this.resetErrors();
    this.spoti.getPlaylists().subscribe({
      next: (result) => {
        this.playlists = result.items ?? [];
      },
      error: (err) => {
        this.playlistError = err?.error?.message || err.message || 'Error cargando playlists';
      }
    });
  }

  playPlaylist(pl: any): void {
    if (!pl?.uri || !this.currentDevice?.id) {
      this.playlistError = 'No se puede reproducir la playlist (falta dispositivo o uri)';
      return;
    }
    const url = `https://api.spotify.com/v1/me/player/play?device_id=${this.currentDevice.id}`;
    const body = { context_uri: pl.uri };
    const headers = {
      'Authorization': `Bearer ${this.spoti.getStoredToken()}`,
      'Content-Type': 'application/json'
    };
    this.http.put(url, body, { headers }).subscribe({
      next: () => {
        this.getCurrentPlayList();
        this.getQueue();
      },
      error: (err: any) => {
        this.playlistError = err?.error?.message || err.message || 'Error al reproducir la playlist';
      }
    });
  }

  getCurrentPlayList(): void {
    this.resetErrors();
    this.spoti.getCurrentPlayback().subscribe({
      next: (result) => {
        this.currentPlaylist = result?.context;
        this.currentlyPlaying = result?.item;
        if (!this.currentPlaylist) {
          this.currentPlaylistError = 'No hay playlist en reproducción';
        }
      },
      error: (err) => {
        this.currentPlaylistError = err?.error?.message || err.message || 'Error cargando reproducción actual';
      }
    });
  }

  getQueue(): void {
    this.resetErrors();
    this.spoti.getQueue().subscribe({
      next: (result) => {
        this.queue = result?.queue ?? [];
        this.currentlyPlaying = result?.currently_playing || this.currentlyPlaying;
      },
      error: (err) => {
        this.playlistError = err?.error?.message || err.message || 'Error cargando cola de reproducción';
      }
    });
  }

  searchTracks(): void {
    this.resetErrors();
    this.spoti.searchTracks(this.title, this.artist).subscribe({
      next: (result) => {
        this.tracks = result?.tracks?.items ?? [];
        if (!this.tracks.length) {
          this.songError = 'No hay resultados para la búsqueda';
        }
      },
      error: (err) => {
        this.songError = err?.error?.message || err.message || 'Error buscando canciones';
      }
    });
  }

  formatArtists(item: any): string {
    const artists = item?.artists ?? [];
    return artists.map((a: any) => a?.name).filter(Boolean).join(', ');
  }

}
