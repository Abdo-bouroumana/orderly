import { admin, employee, tokens } from './core/auth/testing';
import { TestApp } from './testing';

/** The real routes and the real guards. */
describe('Routes', () => {
  it('sends visitors to the login page, which remembers where they were going', async () => {
    const app = await TestApp.start();
    expect(await app.open('/')).toBe('/login');
    expect(await app.open('/my/orders')).toBe('/login?returnUrl=%2Fmy%2Forders');
    expect(await app.open('/admin/users')).toBe('/login?returnUrl=%2Fadmin%2Fusers');
    expect(await app.open('/forgot-password')).toBe('/forgot-password');
  });

  it('keeps employees out of the administration', async () => {
    const app = await TestApp.start(employee);
    expect(await app.open('/')).toBe('/my/orders');
    expect(await app.open('/my')).toBe('/my/orders');
    expect(await app.open('/login')).toBe('/my/orders');
    expect(await app.open('/admin/users')).toBe('/my/orders');
    expect(app.text).not.toContain('Audit log');
  });

  it('gives admins both areas', async () => {
    const app = await TestApp.start(admin);
    expect(await app.open('/')).toBe('/admin/dashboard');
    expect(await app.open('/admin')).toBe('/admin/dashboard');
    expect(await app.open('/my/orders')).toBe('/my/orders');
    expect(app.text).toContain('Audit log');
  });

  it('shows "not found" for an unknown address', async () => {
    const app = await TestApp.start();
    expect(await app.open('/nothing/here')).toBe('/nothing/here');
    expect(app.text).toContain('Page not found');
  });
});

describe('Sign in', () => {
  let app: TestApp;
  beforeEach(async () => {
    app = await TestApp.start();
    await app.open('/login?returnUrl=%2Fprofile');
  });

  async function submit(email: string, password: string) {
    await app.type('email', email);
    await app.type('password', password);
    await app.click('Sign in');
  }

  it('checks the fields before calling the API', async () => {
    expect(app.text).not.toContain('required'); // nothing typed yet, no reproach
    await submit('', '');
    await app.sees('Email is required.');
    await app.sees('Password is required.');
    await submit('ali', 'secret');
    await app.sees('Email is not valid.');
    app.http.expectNone('/api/auth/login');
  });

  it('shows the message of the API, then opens the page asked for', async () => {
    void submit(employee.email, 'wrong');
    (await app.request('POST', '/api/auth/login')).flush(
      { code: 'INVALID_CREDENTIALS', detail: 'Wrong email or password.' },
      { status: 401, statusText: 'Unauthorized' },
    );
    await app.sees('Wrong email or password.');

    void submit(employee.email, 'secret');
    const accepted = await app.request('POST', '/api/auth/login');
    expect(accepted.request.body).toEqual({ email: employee.email, password: 'secret' });
    accepted.flush({ ...tokens('token'), user: employee });
    await vi.waitFor(() => expect(app.url).toBe('/profile'));
  });
});
