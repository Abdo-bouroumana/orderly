import { employee } from '../../core/auth/testing';
import { ReturnRequest } from '../../core/models/return-request.model';
import { chairDetails, TestApp } from '../../testing';

const tomorrow = new Date(Date.now() + 24 * 3600 * 1000).toISOString();
const delivered = { ...chairDetails, status: 'DELIVERED', deliveredAt: chairDetails.createdAt };
const accepted: ReturnRequest = {
  id: 7,
  order: { id: 42, title: 'Office chair', owner: chairDetails.owner },
  reason: 'A wheel is broken.',
  status: 'ACCEPTED',
  adminComment: null,
  createdAt: '2026-10-04T08:00:00Z',
  decidedAt: '2026-10-04T11:30:00Z',
  decidedBy: { id: 5, firstName: 'Omar', lastName: 'Kaci' },
  allowedActions: [],
};

describe('Order details', () => {
  async function open(order: object): Promise<TestApp> {
    const app = await TestApp.start(employee);
    await app.open('/my/orders/42');
    (await app.request('GET', '/api/me/orders/42')).flush(order);
    await app.sees('Return requests');
    return app;
  }

  it('offers a return while it is possible', async () => {
    const app = await open({
      ...delivered,
      returnWindowEndsAt: tomorrow,
      allowedActions: ['REQUEST_RETURN'],
    });
    expect(app.text).toContain('Return possible until');
    await app.click('Request a return');
    await app.click('Send the request');
    await app.sees('Please explain the problem.');
  });

  it('no longer offers one after an accepted return', async () => {
    const app = await open({
      ...delivered,
      returnWindowEndsAt: tomorrow,
      returnRequests: [accepted],
      allowedActions: [],
    });
    expect(app.text).toContain('Omar Kaci, Oct 4, 2026. No comment.');
    expect(app.text).toContain('Return period ends');
    expect(app.text).not.toContain('Return possible until');
    expect(app.text).not.toContain('Request a return');
  });
});
