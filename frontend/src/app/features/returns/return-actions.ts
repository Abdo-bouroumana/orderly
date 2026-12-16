import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { toast } from '@spartan-ng/brain/sonner';
import { firstValueFrom } from 'rxjs';
import { ReturnRequest } from '../../core/models/return-request.model';
import { day, fullName } from '../../shared/format';
import { ActionDialogs } from '../../shared/ui/action-dialog';

/** What can be done to a return request. true = the page should reload its data. */
@Service()
export class ReturnActions {
  private readonly http = inject(HttpClient);
  private readonly dialogs = inject(ActionDialogs);

  async withdraw(request: ReturnRequest): Promise<boolean> {
    const done = await this.dialogs.open({
      title: 'Withdraw this request?',
      subject: `${request.order.title} #${request.order.id}`,
      text: ". You can send a new one if the 7-day return period isn't over.",
      confirm: { label: 'Withdraw', icon: 'lucideUndo2' },
      keep: 'Keep it',
      action: () => this.post(`/api/me/return-requests/${request.id}/withdraw`, null),
    });
    if (done) toast.success('Return request withdrawn.');
    return done;
  }

  async accept(request: ReturnRequest): Promise<boolean> {
    const owner = fullName(request.order.owner);
    const done = await this.dialogs.open({
      title: 'Accept this return?',
      ...this.context(request),
      field: {
        label: 'Comment',
        max: 2000,
        hint: `For example, where to bring the product. ${owner} will receive it.`,
      },
      confirm: { label: 'Accept return', icon: 'lucideCheck' },
      keep: 'Close',
      action: (comment) =>
        this.post(`/api/admin/return-requests/${request.id}/accept`, { comment }),
    });
    if (done) toast.success(`Return accepted. ${owner} was notified.`);
    return done;
  }

  async reject(request: ReturnRequest): Promise<boolean> {
    const owner = fullName(request.order.owner);
    const done = await this.dialogs.open({
      title: 'Reject this return?',
      ...this.context(request),
      field: {
        label: 'Reason',
        max: 2000,
        hint: `${owner} will receive this reason.`,
        requiredMessage: 'A reason is required to reject a return.',
      },
      confirm: { label: 'Reject return', icon: 'lucideX', danger: true },
      keep: 'Close',
      action: (comment) =>
        this.post(`/api/admin/return-requests/${request.id}/reject`, { comment }),
    });
    if (done) toast.success(`Return rejected. ${owner} was notified.`);
    return done;
  }

  /** Everything needed to decide is in the dialog. */
  private context(request: ReturnRequest) {
    return {
      facts: [
        { label: 'Order', value: `${request.order.title} #${request.order.id}` },
        { label: 'Employee', value: fullName(request.order.owner) },
        { label: 'Sent', value: day(request.createdAt) },
      ],
      explanation: request.reason,
    };
  }

  private post(url: string, body: unknown): Promise<unknown> {
    return firstValueFrom(this.http.post(url, body));
  }
}
