import { admin } from '../../core/auth/testing';
import { ReturnRequest } from '../../core/models/return-request.model';
import { chairDetails, pageOf, TestApp } from '../../testing';

const order = { id: 42, title: 'Office chair', owner: chairDetails.owner };
const request: ReturnRequest = {
  id: 7,
  order,
  reason: 'A wheel is broken.',
  status: 'PENDING',
  adminComment: null,
  createdAt: '2026-10-04T08:00:00Z',
  decidedAt: null,
  decidedBy: null,
  allowedActions: ['ACCEPT', 'REJECT'],
};

describe('Administration', () => {
  let app: TestApp;
  beforeEach(async () => (app = await TestApp.start(admin)));

  it('needs a reason to cancel the order of someone else', async () => {
    await app.open('/admin/orders/42');
    (await app.request('GET', '/api/admin/orders/42')).flush(chairDetails);
    await app.click('Cancel order');
    await app.sees('Ali Benali will receive this reason.');
    await app.click('Cancel order');
    await app.sees('A reason is required when an admin cancels an order.');
    app.http.expectNone('/api/admin/orders/42/cancel');
  });

  it('explains the four-eyes rule on their own order, instead of buttons', async () => {
    const mine = { ...chairDetails, owner: admin, createdBy: admin, allowedActions: [] };
    await app.open('/admin/orders/42');
    (await app.request('GET', '/api/admin/orders/42')).flush(mine);
    await app.sees('This is your own order: another admin must handle it.');
    expect(document.querySelectorAll('main button[hlmBtn]').length).toBe(0);
  });

  it('opens the returns on the pending ones', async () => {
    await app.open('/admin/return-requests');
    const first = await app.request('GET', '/api/admin/return-requests');
    expect(first.request.params.get('status')).toBe('PENDING');
    first.flush(pageOf([]));
    await app.sees('No return requests to review.');

    await app.click('All');
    const all = await app.request('GET', '/api/admin/return-requests');
    expect(all.request.params.has('status')).toBe(false);
  });

  it('sends whole days, from midnight to the next midnight', async () => {
    await app.open('/admin/return-requests?from=2026-10-04&to=2026-10-04');
    const { params } = (await app.request('GET', '/api/admin/return-requests')).request;
    expect(params.get('from')).toBe(new Date(2026, 9, 4).toISOString());
    expect(params.get('to')).toBe(new Date(2026, 9, 5).toISOString());
  });

  it('rejects a return with a reason, the whole explanation in view', async () => {
    await app.open('/admin/return-requests');
    (await app.request('GET', '/api/admin/return-requests')).flush(pageOf([request]));
    await app.click('Reject');
    await app.click('Reject return');
    await app.sees('A reason is required to reject a return.');
    await app.type('dialog-text', 'Wheel replaced.');
    await app.click('Reject return');
    const sent = await app.request('POST', '/api/admin/return-requests/7/reject');
    expect(sent.request.body).toEqual({ comment: 'Wheel replaced.' });
  });

  it('says under the email that it is already used', async () => {
    await app.open('/admin/users/new');
    await app.type('firstName', 'Lina');
    await app.type('lastName', 'Cherif');
    await app.type('email', 'ali@company.com');
    await app.click('Create and send the invitation');
    (await app.request('POST', '/api/admin/users')).flush(
      { code: 'EMAIL_ALREADY_USED', detail: 'Another account already uses this email.' },
      { status: 409, statusText: 'Conflict' },
    );
    await app.sees('Another account already uses this email.');
    expect(document.getElementById('email-error')).not.toBeNull();
  });
});

describe('Menu', () => {
  const sections = () =>
    [...document.querySelectorAll('[hlmSidebarGroupLabel]')].map((s) => s.textContent.trim());

  it('has no "My space" for the founder, who never has orders', async () => {
    await (await TestApp.start({ ...admin, founder: true })).open('/admin/dashboard');
    expect(sections()).toEqual(['Administration']);
  });

  it('has both parts for the other admins', async () => {
    await (await TestApp.start(admin)).open('/admin/dashboard');
    expect(sections()).toEqual(['My space', 'Administration']);
  });
});
