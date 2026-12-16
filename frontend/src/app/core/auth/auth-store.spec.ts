import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from './auth-store';
import { admin, employee, nextRequest, tokens, unauthorized } from './testing';

describe('AuthStore', () => {
  let auth: AuthStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });
    auth = TestBed.inject(AuthStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.unstubAllGlobals();
  });

  async function login(user = employee) {
    const done = auth.login({ email: user.email, password: 'secret' });
    http.expectOne('/api/auth/login').flush({ ...tokens('token-1'), user });
    await done;
  }

  it('knows the user after the login', async () => {
    expect(auth.homeUrl()).toBe('/login');
    await login();
    expect(auth.user()).toEqual(employee);
    expect(auth.accessToken).toBe('token-1');
    expect(auth.homeUrl()).toBe('/my/orders');
  });

  it('sends admins to the dashboard', async () => {
    await login(admin);
    expect(auth.homeUrl()).toBe('/admin/dashboard');
  });

  it('never writes the token in the browser storage', async () => {
    await login();
    expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain('token-1');
  });

  it('restores the session after a page reload', async () => {
    const done = auth.restore();
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('token-2'));
    (await nextRequest(http, '/api/me')).flush(employee);
    await done;
    expect(auth.user()).toEqual(employee);
    expect(auth.accessToken).toBe('token-2');
  });

  it('starts logged out without a session, or without a server', async () => {
    const noSession = auth.restore();
    (await nextRequest(http, '/api/auth/refresh')).flush(null, unauthorized);
    await noSession;
    expect(auth.isLoggedIn()).toBe(false);

    const noServer = auth.restore();
    (await nextRequest(http, '/api/auth/refresh')).error(new ProgressEvent('error'));
    await noServer;
    expect(auth.isLoggedIn()).toBe(false);
  });

  it('sends one refresh for several callers, then can refresh again', async () => {
    const callers = Promise.all([auth.refresh(), auth.refresh(), auth.refresh()]);
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('token-2')); // fails if there are 3
    expect(await callers).toEqual(['token-2', 'token-2', 'token-2']);

    const later = auth.refresh();
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('token-3'));
    expect(await later).toBe('token-3');
  });

  it('waits for its turn when another tab is refreshing', async () => {
    let giveTurn!: () => void;
    const turn = new Promise<void>((resolve) => (giveTurn = resolve));
    const request = vi.fn((_name: string, send: () => Promise<unknown>) => turn.then(send));
    vi.stubGlobal('navigator', { locks: { request } });

    const done = auth.refresh();
    await Promise.resolve();
    http.expectNone('/api/auth/refresh');

    giveTurn();
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('token-2'));
    expect(await done).toBe('token-2');
  });

  it('stays logged in when the logout fails', async () => {
    await login();
    const failed = auth.logout();
    http.expectOne('/api/auth/logout').error(new ProgressEvent('error'));
    await expect(failed).rejects.toBeDefined();
    expect(auth.isLoggedIn()).toBe(true);

    const done = auth.logout();
    http.expectOne('/api/auth/logout').flush(null);
    await done;
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.accessToken).toBeNull();
  });
});
