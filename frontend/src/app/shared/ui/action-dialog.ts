import { Component, inject, Service, signal } from '@angular/core';
import { form, FormField, FormRoot, maxLength, validate } from '@angular/forms/signals';
import { NgIcon } from '@ng-icons/core';
import { BrnDialogRef, injectBrnDialogContext } from '@spartan-ng/brain/dialog';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmDialogImports, HlmDialogService } from '@spartan-ng/helm/dialog';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { HlmTextarea } from '@spartan-ng/helm/textarea';
import { firstValueFrom } from 'rxjs';
import { toProblem } from '../../core/api/problem';
import { FormErrors } from './form-errors';
import { FormFieldBox } from './form-field';
import { Notice } from './notice';

export interface ActionDialogConfig {
  /** A question or an action: "Cancel this order?" */
  title: string;
  /** What it's about, in bold. text: the rest of the sentence. */
  subject?: string;
  text?: string;
  facts?: { label: string; value: string }[];
  explanation?: string;
  effects?: { icon: string; text: string }[];
  note?: string;
  /** A text to type. requiredMessage: the error when it's empty; without it, it's optional. */
  field?: { label: string; max: number; hint?: string; requiredMessage?: string };
  /** The button says what it does, never "OK". */
  confirm: { label: string; icon?: string; danger?: boolean };
  keep: string;
  /** Does the action. If it fails, the message appears in the dialog, which stays open. */
  action: (text: string | null) => Promise<unknown>;
}

/** The only dialog of the app: every confirmation is a different config. */
@Component({
  selector: 'app-action-dialog',
  imports: [
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    HlmButton,
    HlmDialogImports,
    HlmSpinner,
    HlmTextarea,
    NgIcon,
    Notice,
  ],
  host: { class: 'contents' },
  template: `
    <h2 hlmDialogTitle class="pe-8 text-lg leading-[26px] font-semibold tracking-tight">
      {{ config.title }}
    </h2>

    @if (config.subject || config.text) {
      <p hlmDialogDescription class="text-sm leading-relaxed text-neutral-700">
        <strong class="text-foreground font-semibold">{{ config.subject }}</strong>{{ config.text }}
      </p>
    }
    @if (config.facts; as facts) {
      <dl class="-my-2">
        @for (fact of facts; track fact.label) {
          <div class="border-line grid grid-cols-[100px_1fr] gap-4 border-t py-3 first:border-t-0">
            <dt class="text-muted-foreground">{{ fact.label }}</dt>
            <dd>{{ fact.value }}</dd>
          </div>
        }
      </dl>
    }
    @if (config.explanation) {
      <div class="border-line rounded-lg border bg-neutral-50 px-4 py-3.5">
        <p class="caps mb-1">Explanation</p>
        <p
          class="max-h-48 overflow-y-auto text-[15px] leading-relaxed whitespace-pre-line"
          [textContent]="config.explanation"
        ></p>
      </div>
    }
    @if (config.effects; as effects) {
      <div class="flex flex-col gap-2.5">
        <p class="font-semibold">What happens</p>
        <ul class="flex flex-col gap-2.5">
          @for (effect of effects; track effect.text) {
            <li class="flex items-start gap-2.5">
              <ng-icon [name]="effect.icon" class="mt-0.5 shrink-0 text-base" aria-hidden="true" />
              {{ effect.text }}
            </li>
          }
        </ul>
      </div>
    }
    @if (config.note) {
      <app-notice>{{ config.note }}</app-notice>
    }

    <form [formRoot]="dialogForm" class="flex flex-col gap-5">
      @if (config.field; as field) {
        <app-form-field
          for="dialog-text"
          [label]="field.label"
          [field]="dialogForm.text"
          [hint]="field.hint"
          [optional]="!field.requiredMessage"
          [max]="field.max"
        >
          <textarea hlmTextarea id="dialog-text" rows="4" [formField]="dialogForm.text"></textarea>
        </app-form-field>
      }
      <app-form-errors [form]="dialogForm()" />

      <div class="flex flex-wrap justify-end gap-2 pt-1">
        <button hlmBtn variant="outline" type="button" (click)="close(false)">
          {{ config.keep }}
        </button>
        <button
          hlmBtn
          type="submit"
          [variant]="config.confirm.danger ? 'destructive' : 'default'"
          [disabled]="dialogForm().submitting()"
        >
          @if (dialogForm().submitting()) {
            <hlm-spinner aria-label="In progress" />
          } @else if (config.confirm.icon) {
            <ng-icon [name]="config.confirm.icon" aria-hidden="true" />
          }
          {{ config.confirm.label }}
        </button>
      </div>
    </form>
  `,
})
export class ActionDialog {
  private readonly ref = inject<BrnDialogRef<boolean>>(BrnDialogRef);
  protected readonly config = injectBrnDialogContext<{ config: ActionDialogConfig }>().config;

  private readonly model = signal({ text: '' });
  protected readonly dialogForm = form(
    this.model,
    (path) => {
      const field = this.config.field;
      if (!field) return;
      maxLength(path.text, field.max, {
        message: `${field.label} must be at most ${field.max} characters.`,
      });
      validate(path.text, ({ value }) =>
        field.requiredMessage && !value().trim()
          ? { kind: 'required', message: field.requiredMessage }
          : undefined,
      );
    },
    {
      submission: {
        action: async () => {
          try {
            await this.config.action(this.model().text.trim() || null);
          } catch (error) {
            const problem = toProblem(error);
            return { kind: problem.code, message: problem.errors[0]?.message ?? problem.detail };
          }
          this.close(true);
          return undefined;
        },
      },
    },
  );

  protected close(done: boolean): void {
    this.ref.close(done);
  }
}

@Service()
export class ActionDialogs {
  private readonly dialogs = inject(HlmDialogService);

  /** Resolves to true if the action was done, false if the dialog was closed. */
  async open(config: ActionDialogConfig): Promise<boolean> {
    const ref = this.dialogs.open<boolean>(ActionDialog, { context: { config } });
    return (await firstValueFrom(ref.closed$, { defaultValue: false })) === true;
  }
}
