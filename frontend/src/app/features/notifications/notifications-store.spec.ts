import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AppNotification, NotificationType } from '../../core/models/notification.model';
import { timeAgo } from '../../shared/format';
import { pageOf } from '../../testing';
import { NotificationsStore, notificationUrl } from './notifications-store';

const URL = '/api/me/notifications';
const item = (id: number, type: NotificationType = 'ORDER_EDITED'): AppNotification => ({
  id,
  type,
  message: `Message ${id}`,
  target: { type: 'ORDER', id: 42 },
  createdAt: '2026-12-15T09:30:00Z',
  readAt: null,
});

describe('Notifications', () => {
  let store: NotificationsStore;
  let http: HttpTestingController;
  const list = () => http.expectOne((request) => request.url === URL);
  const settle = () => new Promise((resolve) => setTimeout(resolve));

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });
    store = TestBed.inject(NotificationsStore);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => vi.useRealTimers());

  it('asks for the number now, then every minute, until it is stopped', () => {
    vi.useFakeTimers();
    const stop = store.watch();
    http.expectOne(`${URL}/unread-count`);
    vi.advanceTimersByTime(59_000);
    http.expectNone(`${URL}/unread-count`);
    vi.advanceTimersByTime(1_000);
    http.expectOne(`${URL}/unread-count`);
    stop();
    vi.advanceTimersByTime(120_000);
    http.expectNone(`${URL}/unread-count`);
  });

  it('never shows one twice when a new one shifts the pages', async () => {
    void store.open();
    list().flush({ ...pageOf([item(5), item(4)]), totalPages: 2 });
    await settle();
    expect(store.hasOlder()).toBe(true);
    void store.loadOlder();
    list().flush({ ...pageOf([item(4), item(3)]), totalPages: 2 });
    await settle();
    expect(store.items()?.map((shown) => shown.id)).toEqual([5, 4, 3]);
  });

  it('marks one as read at once', async () => {
    void store.open();
    list().flush(pageOf([item(5), item(4)]));
    await settle();
    http.expectOne(`${URL}/unread-count`).flush({ count: 2 });
    await settle();
    void store.markRead(store.items()![0]);
    http.expectOne(`${URL}/5/read`);
    expect(store.unread()).toBe(1);
    expect(store.items()!.map((shown) => !!shown.readAt)).toEqual([true, false]);
  });

  it('opens the right page', () => {
    expect(notificationUrl(item(1, 'ORDER_TO_REVIEW'))).toBe('/admin/orders/42');
    expect(notificationUrl(item(1, 'ORDER_STATUS_CHANGED'))).toBe('/my/orders/42');
    expect(notificationUrl(item(1, 'RETURN_TO_REVIEW'))).toBe('/admin/return-requests');
    expect(notificationUrl(item(1, 'ACCOUNT_CHANGED'))).toBe('/profile');
  });

  it('says how long ago', () => {
    const now = Date.parse('2026-12-15T12:00:00Z');
    expect(timeAgo('2026-12-15T11:59:40Z', now)).toBe('Just now');
    expect(timeAgo('2026-12-15T11:18:00Z', now)).toBe('42 min ago');
    expect(timeAgo('2026-12-15T09:30:00Z', now)).toBe('2 h ago');
    expect(timeAgo('2026-12-12T12:00:00Z', now)).toBe('3 days ago');
    expect(timeAgo('2026-10-01T12:00:00Z', now)).toBe('Oct 1, 2026');
  });
});
