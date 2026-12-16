import { admin, employee } from '../../core/auth/testing';
import { UserSummary } from '../../core/models/user.model';
import { chairDetails, pageOf, TestApp } from '../../testing';

describe('Order form', () => {
  it('checks the fields, then sends the order and opens it', async () => {
    const app = await TestApp.start(employee);
    await app.open('/my/orders/new');
    await app.type('quantity', '');
    await app.click('Send the order');
    await app.sees('Title is required.');
    await app.sees('Quantity is required for a product.');
    await app.sees('Please explain why you need this.');

    await app.type('title', ' Office chair ');
    await app.type('quantity', '0');
    await app.sees('Quantity must be at least 1.');
    await app.type('quantity', '2');
    await app.type('comment', 'Broken.');
    await app.click('Send the order');
    const sent = await app.request('POST', '/api/me/orders');
    expect(sent.request.body).toEqual({
      title: 'Office chair',
      type: 'PRODUCT',
      quantity: 2,
      comment: 'Broken.',
    });
    sent.flush(chairDetails);
    await vi.waitFor(() => expect(app.url).toBe('/my/orders/42')); // no "leave without saving?"
  });

  it('has no quantity for a service', async () => {
    const app = await TestApp.start(employee);
    await app.open('/my/orders/new');
    document.querySelector<HTMLInputElement>('input[value=SERVICE]')!.click();
    await app.type('title', 'Repair');
    await app.type('comment', 'It leaks.');
    expect(document.getElementById('quantity')).toBeNull();
    await app.click('Send the order');
    const sent = await app.request('POST', '/api/me/orders');
    expect(sent.request.body).toMatchObject({ type: 'SERVICE', quantity: null });
  });

  it('asks before losing what was typed', async () => {
    const app = await TestApp.start(employee);
    await app.open('/my/orders/new');
    await app.type('title', 'Office chair');
    await app.click('Cancel');
    await app.sees('Leave without saving?');
    await app.click('Stay on this page');
    expect(app.url).toBe('/my/orders/new');

    await app.click('Cancel');
    await app.click('Leave');
    await vi.waitFor(() => expect(app.url).toBe('/my/orders'));
  });

  it("can't edit an order that is no longer pending", async () => {
    const app = await TestApp.start(employee);
    await app.open('/my/orders/42/edit');
    const confirmed = { ...chairDetails, status: 'CONFIRMED', allowedActions: ['CANCEL'] };
    (await app.request('GET', '/api/me/orders/42')).flush(confirmed);
    await app.sees("This order can't be edited any more.");
  });

  it('lets an admin choose an employee, but not themselves nor the founder', async () => {
    const app = await TestApp.start(admin);
    const user = (id: number, firstName: string, founder = false): UserSummary => ({
      ...employee,
      id,
      firstName,
      founder,
      status: 'ACTIVE',
      deleted: false,
      allowedActions: [],
    });
    await app.open('/admin/orders/new');
    await app.click('Create the order');
    await app.sees('The user is required.');

    await app.type('employee', 'ben');
    const searches = await vi.waitFor(() => {
      const found = app.http.match((request) => request.url === '/api/admin/users');
      expect(found.length).toBe(2); // by last name, and by first name
      return found;
    });
    expect(searches[0].request.params.get('status')).toBe('ACTIVE');
    searches[0].flush(pageOf([user(12, 'Ali'), user(1, 'Karim', true), user(admin.id, 'Sara')]));
    searches[1].flush(pageOf([user(12, 'Ali')]));

    await app.sees('Ali Benali');
    expect(document.querySelectorAll('[role=option]').length).toBe(1);
    document.querySelector<HTMLElement>('[role=option]')!.click();
    await app.sees('Ali Benali will be notified that you placed this order.');

    await app.type('title', 'Shredder');
    await app.type('comment', 'By phone.');
    await app.click('Create the order');
    const sent = await app.request('POST', '/api/admin/orders');
    expect(sent.request.body).toMatchObject({ userId: 12, title: 'Shredder', quantity: 1 });
  });
});
