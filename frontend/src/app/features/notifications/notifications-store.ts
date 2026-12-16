import { HttpClient } from '@angular/common/http';
import { inject, Service, signal } from '@angular/core';
import { toast } from '@spartan-ng/brain/sonner';
import { firstValueFrom } from 'rxjs';
import { toProblem } from '../../core/api/problem';
import { AppNotification } from '../../core/models/notification.model';
import { Page } from '../../core/models/page.model';

const URL = '/api/me/notifications';
const EVERY_MINUTE = 60_000;

/** The bell: the number of unread notifications, and the list when the panel is open. */
@Service()
export class NotificationsStore {
  private readonly http = inject(HttpClient);
  private nextPage = 0;

  readonly unread = signal(0);
  /** undefined = not loaded yet. */
  readonly items = signal<AppNotification[] | undefined>(undefined);
  readonly hasOlder = signal(false);
  readonly problem = signal<string | null>(null);

  /** Asks for the number now, then every minute (C9). Returns the function that stops it. */
  watch(): () => void {
    const refresh = () => {
      // A hidden tab asks nothing: it catches up when it's shown again
      if (document.visibilityState === 'visible') void this.refreshCount();
    };
    refresh();
    const timer = setInterval(refresh, EVERY_MINUTE);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', refresh);
      this.unread.set(0);
      this.items.set(undefined);
    };
  }

  async open(): Promise<void> {
    this.nextPage = 0;
    this.items.set(undefined);
    await this.loadOlder();
    void this.refreshCount();
  }

  async loadOlder(): Promise<void> {
    this.problem.set(null);
    try {
      const page = await firstValueFrom(
        this.http.get<Page<AppNotification>>(URL, { params: { page: this.nextPage, size: 10 } }),
      );
      // A notification that arrived meanwhile shifts the pages: don't show one twice
      const shown = this.items() ?? [];
      const known = new Set(shown.map((item) => item.id));
      this.items.set([...shown, ...page.content.filter((item) => !known.has(item.id))]);
      this.nextPage++;
      this.hasOlder.set(this.nextPage < page.totalPages);
    } catch (error) {
      this.problem.set(toProblem(error).detail);
    }
  }

  async markRead(notification: AppNotification): Promise<void> {
    if (notification.readAt) return;
    this.showAsRead((item) => item.id === notification.id);
    this.unread.update((count) => Math.max(0, count - 1));
    // If this fails, it's simply still unread next time: not worth bothering anyone
    await firstValueFrom(this.http.post(`${URL}/${notification.id}/read`, null)).catch(() => null);
  }

  async markAllRead(): Promise<void> {
    try {
      await firstValueFrom(this.http.post(`${URL}/read-all`, null));
      this.showAsRead(() => true);
      this.unread.set(0);
    } catch (error) {
      toast.error(toProblem(error).detail);
    }
  }

  private async refreshCount(): Promise<void> {
    try {
      const { count } = await firstValueFrom(
        this.http.get<{ count: number }>(`${URL}/unread-count`),
      );
      this.unread.set(count);
    } catch {
      // Keep the last known number, and try again in a minute
    }
  }

  private showAsRead(which: (item: AppNotification) => boolean): void {
    const readAt = new Date().toISOString();
    this.items.update((items) =>
      items?.map((item) => (which(item) && !item.readAt ? { ...item, readAt } : item)),
    );
  }
}

/** The page a notification is about. */
export function notificationUrl({ type, target }: AppNotification): string {
  switch (type) {
    case 'ORDER_TO_REVIEW':
      return `/admin/orders/${target.id}`;
    case 'RETURN_TO_REVIEW':
      return '/admin/return-requests';
    case 'RETURN_DECIDED':
      return '/my/return-requests';
    case 'ACCOUNT_CHANGED':
      return '/profile';
    default:
      return `/my/orders/${target.id}`;
  }
}
