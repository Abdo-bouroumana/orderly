import { Component, computed, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { OrderDetails } from '../../core/models/order.model';
import { DayPipe } from '../../shared/format';

interface Step {
  label: string;
  date: string | null;
  state: 'done' | 'current' | 'todo' | 'cancelled';
}

/** Pending, Confirmed, Delivered: where the order is. A cancelled order stops there. */
@Component({
  selector: 'app-order-progress',
  imports: [DayPipe, NgIcon],
  template: `
    <ol class="flex" aria-label="Progress">
      @for (step of steps(); track step.label; let last = $last) {
        <li
          class="flex min-w-0 flex-col gap-2.5"
          [class.flex-1]="!last"
          [attr.aria-current]="
            step.state === 'current' || step.state === 'cancelled' ? 'step' : null
          "
        >
          <div class="flex items-center" aria-hidden="true">
            @switch (step.state) {
              @case ('done') {
                <span
                  class="bg-primary flex size-7 shrink-0 items-center justify-center rounded-full text-[15px] text-white"
                  ><ng-icon name="lucideCheck"
                /></span>
              }
              @case ('current') {
                <span
                  class="border-primary flex size-7 shrink-0 items-center justify-center rounded-full border-2"
                  ><span class="bg-primary size-2.5 rounded-full"></span
                ></span>
              }
              @case ('cancelled') {
                <span
                  class="flex size-7 shrink-0 items-center justify-center rounded-full border border-dashed border-neutral-500 text-[15px] text-neutral-700"
                  ><ng-icon name="lucideBan"
                /></span>
              }
              @default {
                <span class="border-input size-7 shrink-0 rounded-full border"></span>
              }
            }
            @if (!last) {
              <span
                class="mx-3 flex-1 border-t-2"
                [class]="
                  cancelled() ? 'border-dashed' : step.state === 'done' ? 'border-primary' : ''
                "
              ></span>
            }
          </div>
          <div class="flex flex-col gap-0.5">
            <span
              [class]="
                step.state === 'todo'
                  ? 'text-subtle'
                  : step.state === 'done'
                    ? 'font-medium'
                    : 'font-semibold'
              "
              >{{ step.label }}</span
            >
            <span class="text-muted-foreground text-[13px]">{{ step.date | day }}</span>
          </div>
        </li>
      }
    </ol>
  `,
})
export class OrderProgress {
  readonly order = input.required<OrderDetails>();
  protected readonly cancelled = computed(() => this.order().status === 'CANCELLED');

  protected readonly steps = computed<Step[]>(() => {
    const { status, createdAt, deliveredAt, cancelledAt } = this.order();
    if (status === 'CANCELLED') {
      return [
        { label: 'Pending', date: createdAt, state: 'done' },
        { label: 'Cancelled', date: cancelledAt, state: 'cancelled' },
      ];
    }
    const position = ['PENDING', 'CONFIRMED', 'DELIVERED'].indexOf(status);
    const state = (step: number) =>
      step < position || status === 'DELIVERED' ? 'done' : step === position ? 'current' : 'todo';
    return [
      { label: 'Pending', date: createdAt, state: state(0) },
      // The API doesn't give the date of the confirmation to the owner
      { label: 'Confirmed', date: null, state: state(1) },
      { label: 'Delivered', date: deliveredAt, state: state(2) },
    ];
  });
}
