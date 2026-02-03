import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { User } from '../user';
import { HttpClient } from '@angular/common/http';
import { SpotifyService } from '../spotify.service';

@Component({
  selector: 'app-login',
  imports: [CommonModule, ReactiveFormsModule],
  standalone: true,
  templateUrl: './login.html',
  styleUrl: './login.css'
})
export class Login {

    forgotPassword(event: Event) {
      event.preventDefault();
      const email = this.loginForm.value.email;
      if (!email) {
        this.errorMessage = 'Introduce tu email para recuperar la contraseña.';
        return;
      }
      this.http.post<any>('http://127.0.0.1:8080/users/forgot-password', { email }).subscribe({
        next: (response) => {
          alert('Revisa tu correo para cambiar la contraseña.');
        },
        error: (err) => {
          this.errorMessage = err.error?.message || 'No se pudo enviar el correo de recuperación.';
        }
      });
    }
  loginForm: FormGroup;
  errorMessage: string = '';

  constructor(
    private formBuilder: FormBuilder,
    private http: HttpClient,
    private spoti: SpotifyService
  ) {
    this.loginForm = this.formBuilder.group({
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(8)]]
    });
  }

  onSubmit() {
    if (this.loginForm.valid) {
      const email = this.loginForm.value.email;
      const pwd = this.loginForm.value.password;
      
      this.http.post<any>('http://127.0.0.1:8080/users/login', 
        { email, pwd }, 
        { withCredentials: true }
      ).subscribe({
        next: (response) => {
          // Guardar clientId y bar en SpotifyService y sessionStorage
          this.spoti.clientId = response.clientId;
          sessionStorage.setItem("clientId", response.clientId);
          sessionStorage.setItem("barName", response.bar);
          // Limpiar posibles tokens previos para forzar el login en Spotify
          sessionStorage.removeItem('spotiToken');
          this.spoti.spotiToken = null;
          // Iniciar flujo OAuth 2.0 (Flujo 1)
          this.getToken();
        },
        error: (err) => {
          this.errorMessage = err.error?.message || 'Error en el login';
          console.error('Error:', err);
        }
      });
    }
  }

  // Inicia el flujo OAuth 2.0 con Spotify
  private getToken(): void {
    this.spoti.getToken();
  }
}