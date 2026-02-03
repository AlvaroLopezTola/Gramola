import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { QueueService } from '../queue.service';
import { SpotifyBarQueueService } from '../spotify-bar-queue.service';

@Component({
  selector: 'app-gramola-cliente',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './gramola-cliente.html',
  styleUrl: './gramola-cliente.css'
})
export class GramolaClienteComponent implements OnInit {
    // Cola real de Spotify
    spotifyQueue: any[] = [];
    spotifyQueueError: string = '';
  barId: string = '';
  
  // Búsqueda
  searchTitle: string = '';
  searchArtist: string = '';
  searchResults: any[] = [];
  isSearching: boolean = false;
  searchError: string = '';
  
  // Cola y pago
  selectedSong: any = null;
  songPrice: number = 0;
  isProcessingPayment: boolean = false;
  paymentSuccess: boolean = false;
  queueId: number | null = null;

  constructor(
    private route: ActivatedRoute,
    private queueService: QueueService,
    private spotifyBarQueueService: SpotifyBarQueueService
  ) {}

  ngOnInit(): void {
    // Obtener barId de la URL
    this.barId = this.route.snapshot.paramMap.get('barId') || '';
    if (!this.barId) {
      alert('No se especificó el bar. URL correcta: /gramola-cliente/NombreDelBar');
    }
    else {
      this.loadSpotifyQueue();
    }
  }

  /**
   * Carga la cola real de Spotify del bar
   */
  loadSpotifyQueue(): void {
    this.spotifyQueueError = '';
    this.spotifyBarQueueService.getBarSpotifyQueue(this.barId).subscribe({
      next: (res: any) => {
        // Unificamos la canción actual y la cola si la API lo permite
        const queue = res?.queue ?? [];
        if (res?.currently_playing) {
          this.spotifyQueue = [res.currently_playing, ...queue];
        } else {
          this.spotifyQueue = queue;
        }
      },
      error: (err: any) => {
        this.spotifyQueueError = err?.error?.message || err.message || 'Error cargando la cola de Spotify';
      }
    });
  }


  /**
   * Busca canciones usando el servicio
   */
  searchSongs(): void {
    if (!this.searchTitle && !this.searchArtist) {
      this.searchError = 'Introduce al menos el título o el artista';
      return;
    }

    this.isSearching = true;
    this.searchError = '';
    this.searchResults = [];

    this.queueService.searchSongs(this.barId, this.searchTitle, this.searchArtist).subscribe({
      next: (response) => {
        // Procesar resultados de Spotify
        this.searchResults = response?.tracks?.items || [];
        if (this.searchResults.length === 0) {
          this.searchError = 'No se encontraron resultados';
        }
        this.isSearching = false;
      },
      error: (err) => {
        this.searchError = err?.error?.message || err.message || 'Error al buscar canciones';
        this.isSearching = false;
      }
    });
  }

  /**
   * Selecciona una canción y muestra el diálogo de pago
   */
  selectSong(track: any): void {
    this.selectedSong = track;
    this.paymentSuccess = false;
  }

  /**
   * Confirma el pago y encola la canción
   */
  confirmPayment(): void {
    if (!this.selectedSong) return;

    this.isProcessingPayment = true;

    // Extraer datos de la canción
    const trackId = this.selectedSong.id;
    const trackName = this.selectedSong.name;
    const artist = this.selectedSong.artists?.map((a: any) => a.name).join(', ') || 'Desconocido';
    const albumImage = this.selectedSong.album?.images?.[0]?.url || '';

    // Encolar la canción
    this.queueService.enqueueSong(this.barId, trackId, trackName, artist, albumImage).subscribe({
      next: (response) => {
        this.queueId = response.queueId;
        this.songPrice = response.price;
        // Redirigir a la pantalla de pagos reutilizando el flujo existente
        this.isProcessingPayment = false;
        window.location.href = `/payment?queueId=${this.queueId}&barId=${encodeURIComponent(this.barId)}`;
      },
      error: (err) => {
        alert('Error al añadir la canción: ' + (err?.error?.message || err.message));
        this.isProcessingPayment = false;
      }
    });
  }

  /**
   * Cancela el diálogo de pago
   */
  cancelPayment(): void {
    this.selectedSong = null;
    this.paymentSuccess = false;
    this.queueId = null;
  }

  /**
   * Formatea los artistas para mostrar
   */
  formatArtists(track: any): string {
    return track?.artists?.map((a: any) => a.name).join(', ') || 'Desconocido';
  }
}
