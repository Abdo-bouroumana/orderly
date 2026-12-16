import { Component, contentChild, ElementRef, signal } from '@angular/core';
import { NgIcon } from '@ng-icons/core';

/** Adds the "show password" eye to the input put inside: <input #password type="password"> */
@Component({
  selector: 'app-reveal-password',
  imports: [NgIcon],
  host: { class: 'relative block [&_input]:pe-12' },
  template: `
    <ng-content />
    <button
      type="button"
      class="hover:bg-accent absolute end-0.5 top-0.5 flex size-10 items-center justify-center rounded-sm text-lg text-neutral-600"
      [attr.aria-label]="shown() ? 'Hide password' : 'Show password'"
      (click)="toggle()"
    >
      <ng-icon [name]="shown() ? 'lucideEyeOff' : 'lucideEye'" aria-hidden="true" />
    </button>
  `,
})
export class RevealPassword {
  private readonly password = contentChild.required('password', {
    read: ElementRef<HTMLInputElement>,
  });
  protected readonly shown = signal(false);

  protected toggle(): void {
    this.shown.update((shown) => !shown);
    this.password().nativeElement.type = this.shown() ? 'text' : 'password';
  }
}
