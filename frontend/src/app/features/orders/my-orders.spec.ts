import { employee } from '../../core/auth/testing';
import { chair, pageOf, TestApp } from '../../testing';

const URL = '/api/me/orders';

describe('My orders', () => {
  let app: TestApp;
  beforeEach(async () => (app = await TestApp.start(employee)));

  it('welcomes a new employee, who has no order', async () => {
    await app.open('/my/orders');
    (await app.request('GET', URL)).flush(pageOf([]));
    await app.sees("You haven't ordered anything yet.");
  });

  it('shows only the actions that the API allows', async () => {
    await app.open('/my/orders');
    const delivered = { ...chair, id: 7, title: 'Desk lamp', allowedActions: [] };
    (await app.request('GET', URL)).flush(pageOf([chair, delivered]));
    await app.sees('Desk lamp');
    const buttons = [...document.querySelectorAll('tbody tr')].map((row) =>
      [...row.querySelectorAll('a[hlmBtn], button')].map((button) => button.textContent.trim()),
    );
    expect(buttons).toEqual([['Edit', 'Cancel'], []]);
  });

  it('keeps the filters, the sort and the page in the address', async () => {
    await app.open('/my/orders?status=PENDING&page=2');
    const first = await app.request('GET', URL);
    expect(first.request.params.toString()).toBe('status=PENDING&page=1&size=20');
    first.flush(pageOf([chair], 21, 1));
    await app.sees('21–21 of 21');

    await app.type('filter-title', 'chair');
    const filtered = await app.request('GET', URL);
    expect(app.url).toBe('/my/orders?status=PENDING&title=chair'); // back to the first page
    filtered.flush(pageOf([chair]));

    await app.click('Order');
    const sorted = await app.request('GET', URL);
    expect(sorted.request.params.get('sort')).toBe('title,asc');
    sorted.flush(pageOf([]));
    await app.sees('No results match these filters.');

    await app.click('Clear filters');
    const all = await app.request('GET', URL);
    expect(all.request.params.toString()).toBe('sort=title,asc&page=0&size=20');
  });

  it('cancels after a confirmation, and keeps the dialog open when refused', async () => {
    await app.open('/my/orders');
    (await app.request('GET', URL)).flush(pageOf([chair]));
    await app.click('Cancel');
    await app.sees("Office chair #42. This can't be undone.");

    await app.click('Cancel order');
    const refused = await app.request('POST', `${URL}/42/cancel`);
    expect(refused.request.body).toEqual({ reason: null }); // optional for the owner
    const detail = "A DELIVERED order can't be cancelled.";
    refused.flush(
      { code: 'INVALID_STATUS_TRANSITION', detail },
      { status: 409, statusText: 'Conflict' },
    );
    await app.sees(detail);

    await app.type('dialog-text', ' Found one. ');
    await app.click('Cancel order');
    const accepted = await app.request('POST', `${URL}/42/cancel`);
    expect(accepted.request.body).toEqual({ reason: 'Found one.' });
    accepted.flush({});
    await app.request('GET', URL); // the list is loaded again
  });

  it('can try again after a network problem', async () => {
    await app.open('/my/orders');
    (await app.request('GET', URL)).error(new ProgressEvent('error'));
    await app.sees("The server can't be reached.");
    await app.click('Try again');
    (await app.request('GET', URL)).flush(pageOf([chair]));
    await app.sees('Office chair');
  });
});
