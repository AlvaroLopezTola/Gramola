import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';

@Injectable({
  providedIn: 'root'
})
export class User {
  private registerUrl = 'http://127.0.0.1:8080/users/register';
  private loginUrl = 'http://127.0.0.1:8080/users/login';

  constructor(private http: HttpClient) {}

  register(bar: string, email: string, pwd1: string, pwd2: string, clientId: string, clientSecret: string, subscriptionType: string) {
    let info = {
      bar: bar,
      email: email,
      pwd1: pwd1, 
      pwd2: pwd2,
      clientId: clientId,
      clientSecret: clientSecret,
      subscriptionType: subscriptionType
    }
    return this.http.post<any>(this.registerUrl, info, { withCredentials: true });
  }

  login(email: string, pwd: string) {
    let info = {
      email: email,
      pwd: pwd
    }
    return this.http.post<string>(this.loginUrl, info, { withCredentials: true });
  }
}

