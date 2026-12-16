import { Component, computed, DestroyRef, inject } from '@angular/core';
import { Router } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmPopoverImports } from '@spartan-ng/helm/popover';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { AppNotification } from '../../core/models/notification.model';
import { timeAgo } from '../../shared/format';
import { NotificationsStore, notificationUrl } from './notifications-store';

@Component({
  selector: 'app-notification-bell',
  imports: [HlmButton, HlmPopoverImports, HlmSpinner, NgIcon],
  template: `
    <hlm-popover align="end" sideOffset="8" (stateChanged)="opened($event)">
      <button
        hlmPopoverTrigger
        hlmBtn
        variant="ghost"
        size="icon"
        class="text-foreground relative text-lg"
        type="button"
        [attr.aria-label]="label()"
      >
        <ng-icon name="lucideBell" class="text-lg" aria-hidden="true" />
        @if (store.unread(); as unread) {
          <span
            class="bg-primary absolute -end-1 -top-1 h-5 min-w-5 rounded-full border-2 border-white px-1 text-center text-[11px] leading-4 font-semibold text-white"
            aria-hidden="true"
            >{{ unread > 9 ? '9+' : unread }}</span
          >
        }
      </button>

      <hlm-popover-content
        *hlmPopoverPortal="let close = close"
        role="dialog"
        aria-label="Notifications"
        class="w-[400px] max-w-[calc(100vw-1rem)] overflow-hidden"
      >
        <div class="flex items-center justify-between gap-3 py-3 ps-4 pe-3">
          <h2 class="flex items-baseline gap-2 text-[15px] font-semibold">
            Notifications
            @if (store.unread(); as unread) {
              <span class="text-[13px] font-normal whitespace-nowrap text-neutral-600"
                >{{ unread }} unread</span
              >
            }
          </h2>
          @if (store.unread()) {
            <button
              hlmBtn
              variant="ghost"
              size="sm"
              class="text-foreground font-medium"
              type="button"
              (click)="store.markAllRead()"
            >
              <ng-icon name="lucideCheckCheck" aria-hidden="true" />Mark all as read
            </button>
          }
        </div>

        <div class="max-h-[min(28rem,70svh)] overflow-y-auto">
          <ul>
            @for (item of store.items(); track item.id) {
              <li class="border-line border-t">
                <button
                  type="button"
                  class="hover:bg-accent flex w-full items-start gap-3 px-4 py-3.5 text-left -outline-offset-2"
                  [class]="item.readAt ? 'text-neutral-700' : 'bg-[#f6f6f6]'"
                  (click)="close(); goTo(item)"
                >
                  <span
                    class="mt-1.5 size-2 shrink-0 rounded-full"
                    [class.bg-primary]="!item.readAt"
                    aria-hidden="true"
                  ></span>
                  <span class="flex min-w-0 flex-col gap-1">
                    <span class="wrap-break-word" [class.font-semibold]="!item.readAt">
                      @if (!item.readAt) {
                        <span class="sr-only">Unread:</span>
                      }
                      {{ item.message }}
                    </span>
                    <span class="text-xs text-neutral-600">{{ timeAgo(item.createdAt) }}</span>
                  </span>
                </button>
              </li>
            } @empty {
              @if (store.items()) {
                <li class="border-line text-muted-foreground border-t px-4 py-10 text-center">
                  You're all caught up.
                </li>
              } @else if (!store.problem()) {
                <li class="border-line flex justify-center border-t py-10"><hlm-spinner /></li>
              }
            }
          </ul>
          @if (store.problem(); as problem) {
            <p class="border-line border-t px-4 py-4" role="alert">{{ problem }}</p>
          }
        </div>

        @if (store.hasOlder() && store.items()) {
          <button
            type="button"
            class="border-line hover:bg-accent h-11 border-t text-[13px] font-semibold -outline-offset-2"
            (click)="store.loadOlder()"
          >
            Show older
          </button>
        }
      </hlm-popover-content>
    </hlm-popover>
  `,
})
export class NotificationBell {
  private readonly router = inject(Router);
  protected readonly store = inject(NotificationsStore);
  protected readonly timeAgo = timeAgo;
  protected readonly label = computed(() =>
    this.store.unread() ? `Notifications, ${this.store.unread()} unread` : 'Notifications',
  );

  constructor() {
    inject(DestroyRef).onDestroy(this.store.watch());
  }

  protected opened(state: string): void {
    if (state === 'open') void this.store.open();
  }

  protected goTo(notification: AppNotification): void {
    void this.store.markRead(notification);
    void this.router.navigateByUrl(notificationUrl(notification));
  }
}
