import { HttpClient } from '@angular/common/http';
import { computed, inject, Service, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { UserProfile } from '../models/user.model';
import { Credentials, LoginResponse, TokenResponse } from './auth.model';

/**
 * Who is logged in (api-contract.md, section 1.3).
 * The access token lives only here, in memory: never in localStorage, where a malicious
 * script could read it. A page reload loses it, and restore() gets a new one.
 */
@Service()
export class AuthStore {
  private readonly http = inject(HttpClient);

  private token: string | null = null;
  private refreshing: Promise<string> | null = null;
  private readonly currentUser = signal<UserProfile | null>(null);

  readonly user = this.currentUser.asReadonly();
  readonly isLoggedIn = computed(() => this.user() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  /** The first page to show, depending on who is asking. */
  readonly homeUrl = computed(() => {
    if (!this.isLoggedIn()) {
      return '/login';
    }
    return this.isAdmin() ? '/admin/dashboard' : '/my/orders';
  });

  get accessToken(): string | null {
    return this.token;
  }

  async login(credentials: Credentials): Promise<void> {
    const response = await firstValueFrom(
      this.http.post<LoginResponse>('/api/auth/login', credentials),
    );
    this.token = response.accessToken;
    this.currentUser.set(response.user);
  }

  /**
   * At startup: the refresh cookie may still be valid. Whatever goes wrong, the app must
   * start: the visitor simply arrives on the login page.
   */
  async restore(): Promise<void> {
    try {
      await this.refresh();
      await this.reloadUser();
    } catch {
      this.clear();
    }
  }

  /** After a change to my own account: the menu must show my new name. */
  async reloadUser(): Promise<void> {
    this.currentUser.set(await firstValueFrom(this.http.get<UserProfile>('/api/me')));
  }

  /** The other sessions end; this one continues, with a new token and a new cookie (AUTH-09). */
  async changePassword(passwords: { currentPassword: string; newPassword: string }): Promise<void> {
    const response = await firstValueFrom(
      this.http.put<TokenResponse>('/api/me/password', passwords),
    );
    this.token = response.accessToken;
  }

  /**
   * Gets a new access token. A refresh token works only once: the backend takes a second
   * use for a theft and ends every session of the user. So two refreshes must never run
   * together. Callers of the same tab share one request...
   */
  refresh(): Promise<string> {
    this.refreshing ??= this.sendRefresh().finally(() => (this.refreshing = null));
    return this.refreshing;
  }

  /** If it fails, the user is still logged in, and the caller must say so. */
  async logout(): Promise<void> {
    await firstValueFrom(this.http.post<void>('/api/auth/logout', null));
    this.clear();
  }

  /** Forgets the user in this tab, without calling the API. */
  clear(): void {
    this.token = null;
    this.currentUser.set(null);
  }

  /**
   * ...and tabs take turns, because they share the cookie: when the lock is free again,
   * the browser already has the new cookie.
   */
  private async sendRefresh(): Promise<string> {
    const send = () => firstValueFrom(this.http.post<TokenResponse>('/api/auth/refresh', null));
    const response =
      'locks' in navigator
        ? await navigator.locks.request('gestionapp-refresh', send)
        : await send();
    this.token = response.accessToken;
    return response.accessToken;
  }
}
