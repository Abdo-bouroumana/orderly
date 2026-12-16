import { TestApp } from '../../testing';
import { newPasswordProblem } from './new-password';

const invitation = { type: 'INVITE', firstName: 'Ali', email: 'ali@company.com' };

describe('Passwords', () => {
  it('has the same rules as the backend', () => {
    expect(newPasswordProblem('1234567')).toContain('at least 8');
    expect(newPasswordProblem('12345678')).toBeNull();
    expect(newPasswordProblem('a'.repeat(65))).toContain('at most 64');
    expect(newPasswordProblem('é'.repeat(40))).toContain('too long'); // 80 bytes
    expect(newPasswordProblem('Ali@Company.com', 'ali@company.com')).toContain('different');
  });

  it('activates an account from the link of the email', async () => {
    const app = await TestApp.start();
    await app.open('/set-password#token=abc');
    const check = await app.request('POST', '/api/auth/token/check');
    expect(check.request.body).toEqual({ token: 'abc' });
    check.flush(invitation);
    await app.sees('Welcome, Ali!');

    await app.type('new-password', 'a-good-password');
    await app.type('confirmation', 'another-one');
    await app.click('Activate my account');
    await app.sees('The two passwords are different.');

    await app.type('confirmation', 'a-good-password');
    await app.click('Activate my account');
    const saved = await app.request('POST', '/api/auth/set-password');
    expect(saved.request.body).toEqual({ token: 'abc', newPassword: 'a-good-password' });
    saved.flush(null);
    await app.sees('Your password is saved');
  });

  it('says when the link is dead, also without a token', async () => {
    const app = await TestApp.start();
    await app.open('/set-password');
    await app.sees('This link is no longer valid');

    await app.open('/login');
    await app.open('/set-password#token=old');
    (await app.request('POST', '/api/auth/token/check')).flush(
      { code: 'INVALID_TOKEN', detail: 'Expired.' },
      { status: 409, statusText: 'Conflict' },
    );
    await app.sees('This link is no longer valid');
  });

  it('never says if an account exists', async () => {
    const app = await TestApp.start();
    await app.open('/forgot-password');
    await app.type('email', 'nobody@company.com');
    await app.click('Send the link');
    (await app.request('POST', '/api/auth/forgot-password')).flush(null);
    await app.sees("If an account exists for this email, you'll receive a link.");
  });
});
