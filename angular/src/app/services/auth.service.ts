
import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthUser {
  id: number;
  name: string;
  email: string;
  role: 'BUYER' | 'REVIEWER' | 'ADMIN';
}

export interface LoginResponse {
  token: string;
  id: number;
  name: string;
  email: string;
  role: 'BUYER' | 'REVIEWER' | 'ADMIN';
}
export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly apiUrl = 'http://localhost:8080/api/auth';

  private readonly tokenKey = 'abc_jwt_token';
  private readonly userKey = 'abc_auth_user';

  currentUser = signal<AuthUser | null>(this.getSavedUser());

  constructor(private http: HttpClient) {}

  // 登入
  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(
      `${this.apiUrl}/login`,
      request
    ).pipe(
      tap(response => {
        localStorage.setItem(this.tokenKey, response.token);

        const user: AuthUser = {
          id: response.id,
          name: response.name,
          email: response.email,
          role: response.role
        };

        localStorage.setItem(this.userKey, JSON.stringify(user));
        this.currentUser.set(user);
      })
    );
  }
// 註冊
register(request: RegisterRequest): Observable<LoginResponse> {
  return this.http.post<LoginResponse>(
    `${this.apiUrl}/register`,
    request
  );
}
  // 取得 Token
  getToken(): string | null {
    return localStorage.getItem(this.tokenKey);
  }

  // 取得登入者
  getUser(): AuthUser | null {
    return this.currentUser();
  }

  // 是否已登入
  isLoggedIn(): boolean {
    return !!this.getToken();
  }

  // 是否為審核人員
  isReviewer(): boolean {
    const role = this.currentUser()?.role;
    return role === 'REVIEWER' || role === 'ADMIN';
  }

  // 登出
  logout(): void {
    localStorage.removeItem(this.tokenKey);
    localStorage.removeItem(this.userKey);
    this.currentUser.set(null);
  }

  // 從瀏覽器讀取已保存的使用者
  private getSavedUser(): AuthUser | null {
    const user = localStorage.getItem(this.userKey);

    if (!user) {
      return null;
    }

    try {
      return JSON.parse(user) as AuthUser;
    } catch {
      return null;
    }
  }
}
