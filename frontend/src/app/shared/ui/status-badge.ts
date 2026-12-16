import { Component, computed, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { OrderStatus } from '../../core/models/order.model';
import { ReturnRequestStatus } from '../../core/models/return-request.model';
import { UserStatus } from '../../core/models/user.model';

export type Status = OrderStatus | ReturnRequestStatus | UserStatus | 'DELETED';

const ATTENTION = 'bg-primary border-primary text-white';
const ACTIVE = 'bg-background border-neutral-950 text-neutral-950';
const DONE = 'border-[#e0e0e0] bg-[#f0f0f0] text-neutral-900';
const MUTED = 'border-dashed border-neutral-400 text-neutral-600';
const NEGATIVE = 'border-red-200 bg-red-50 text-red-800';

const LOOKS: Record<Status, { label: string; icon: string; classes: string }> = {
  PENDING: { label: 'Pending', icon: 'lucideClock', classes: ATTENTION },
  CONFIRMED: { label: 'Confirmed', icon: 'lucideCircleDot', classes: ACTIVE },
  DELIVERED: { label: 'Delivered', icon: 'lucideCircleCheck', classes: DONE },
  CANCELLED: { label: 'Cancelled', icon: 'lucideBan', classes: MUTED },
  ACCEPTED: { label: 'Accepted', icon: 'lucideCircleCheck', classes: DONE },
  REJECTED: { label: 'Rejected', icon: 'lucideCircleX', classes: NEGATIVE },
  WITHDRAWN: { label: 'Withdrawn', icon: 'lucideUndo2', classes: MUTED },
  INVITED: { label: 'Invited', icon: 'lucideMail', classes: `${ACTIVE} border-dashed` },
  ACTIVE: { label: 'Active', icon: 'lucideCircleCheck', classes: DONE },
  INACTIVE: { label: 'Inactive', icon: 'lucideBan', classes: MUTED },
  DELETED: { label: 'Deleted', icon: 'lucideTrash2', classes: NEGATIVE },
};

export const statusLabel = (status: Status): string => LOOKS[status].label;

/** The same status looks the same on every page, and always shows its name. */
@Component({
  selector: 'app-status',
  imports: [NgIcon],
  host: { class: 'inline-flex align-middle' },
  template: `
    <span
      class="inline-flex h-6 items-center gap-1.5 rounded-full border ps-[7px] pe-[9px] text-xs font-medium whitespace-nowrap"
      [class]="look().classes"
    >
      <ng-icon [name]="look().icon" aria-hidden="true" />{{ look().label }}
    </span>
  `,
})
export class StatusBadge {
  readonly status = input.required<Status>();
  protected readonly look = computed(() => LOOKS[this.status()]);
}
