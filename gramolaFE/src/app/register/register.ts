import { Component } from '@angular/core';
import { CommonModule } from '@angular/common'; 
import { FormsModule } from '@angular/forms'; 
import { Router } from '@angular/router';
import { User } from '../user';
@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './register.html',
  styleUrl: './register.css'
})
export class Register {

  goToLogin(event: Event) {
    event.preventDefault();
    this.router.navigate(['/login']);
  }

  bar? : string
  email? : string
  pwd1? : string
  pwd2? : string
  clientId? : string
  clientSecret? : string
  subscriptionType: string = 'monthly';
  registroOK : boolean = false;

  constructor(private service : User, private router: Router) { }

  registrar() {
    this.registroOK = false;
    if (this.pwd1 != this.pwd2) {
      alert('Las contraseñas no coinciden');
      return;
    }

    this.service.register(this.bar!, this.email!, this.pwd1!, this.pwd2!, this.clientId!, this.clientSecret!, this.subscriptionType).subscribe({
      next: (ok) => {
        console.log('Registro exitoso', ok);
        this.registroOK = true;
        alert('Registro exitoso. Revisa tu correo para confirmar la cuenta.');
        // Navegar a la página de pago tras registro exitoso, pasando el tipo de suscripción
        this.router.navigate(['/payment'], { queryParams: { subscriptionType: this.subscriptionType } });
      },
      error: (error) => {
        console.error('Error en el registro', error);
        this.registroOK = false;
        alert('Error en el registro: ' + (error.error?.message || error.message));
      }
    });
  }
}

