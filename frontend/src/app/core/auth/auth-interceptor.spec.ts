import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { authInterceptor } from './auth-interceptor';
import { AuthStore } from './auth-store';
import { employee, nextRequest, tokens, unauthorized } from './testing';

describe('authInterceptor', () => {
  let http: HttpTestingController;
  let auth: AuthStore;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthStore);
    const done = auth.login({ email: employee.email, password: 'secret' });
    http.expectOne('/api/auth/login').flush({ ...tokens('old'), user: employee });
    await done;
  });

  afterEach(() => http.verify());

  const get = (url: string) => firstValueFrom(TestBed.inject(HttpClient).get(url));

  it('adds the token to API requests, and to nothing else', () => {
    void get('/api/me/orders');
    void get('https://other.example/api/data');
    void get('/api/auth/anything');

    const sent = (url: string) => http.expectOne(url).request.headers.get('Authorization');
    expect(sent('/api/me/orders')).toBe('Bearer old');
    expect(sent('https://other.example/api/data')).toBeNull();
    expect(sent('/api/auth/anything')).toBeNull();
  });

  it('refreshes an expired token and sends the request again', async () => {
    const answer = get('/api/me/orders');
    http.expectOne('/api/me/orders').flush(null, unauthorized);
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('new'));

    const again = await nextRequest(http, '/api/me/orders');
    expect(again.request.headers.get('Authorization')).toBe('Bearer new');
    again.flush('orders');
    expect(await answer).toBe('orders');
  });

  it('refreshes once when several requests fail together, even the late ones', async () => {
    const answers = Promise.all([get('/api/a'), get('/api/b'), get('/api/late')]);
    const late = http.expectOne('/api/late');
    http.expectOne('/api/a').flush(null, unauthorized);
    http.expectOne('/api/b').flush(null, unauthorized);
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('new'));
    (await nextRequest(http, '/api/a')).flush('a');
    (await nextRequest(http, '/api/b')).flush('b');

    late.flush(null, unauthorized); // sent with the old token, answered after the refresh
    (await nextRequest(http, '/api/late')).flush('late');
    expect(await answers).toEqual(['a', 'b', 'late']);
  });

  it('goes to the login page when the session is over', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const answers = Promise.allSettled([get('/api/a'), get('/api/b')]);
    http.expectOne('/api/a').flush(null, unauthorized);
    http.expectOne('/api/b').flush(null, unauthorized);
    (await nextRequest(http, '/api/auth/refresh')).flush(null, unauthorized);

    expect((await answers).map((a) => a.status)).toEqual(['rejected', 'rejected']);
    expect(auth.isLoggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledTimes(1);
  });

  it("doesn't log anyone out because of a network problem", async () => {
    const answer = get('/api/me/orders');
    http.expectOne('/api/me/orders').flush(null, unauthorized);
    (await nextRequest(http, '/api/auth/refresh')).error(new ProgressEvent('error'));
    await expect(answer).rejects.toBeDefined();
    expect(auth.isLoggedIn()).toBe(true);
  });

  it("doesn't loop when the new token is refused too, and leaves other errors alone", async () => {
    const answer = get('/api/me/orders');
    http.expectOne('/api/me/orders').flush(null, unauthorized);
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('new'));
    (await nextRequest(http, '/api/me/orders')).flush(null, unauthorized);
    await expect(answer).rejects.toMatchObject({ status: 401 });

    const forbidden = get('/api/admin/users');
    http.expectOne('/api/admin/users').flush(null, { status: 403, statusText: 'Forbidden' });
    await expect(forbidden).rejects.toMatchObject({ status: 403 });
  });
});
