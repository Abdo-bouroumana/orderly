import { Directive, input, signal } from '@angular/core';
import { BrnButton } from '@spartan-ng/brain/button';
import { classes } from '@spartan-ng/helm/utils';
import { cva, type VariantProps } from 'class-variance-authority';
import type { ClassValue } from 'cn';
import { injectBrnButtonConfig } from './hlm-button.token';

export const buttonVariants = cva(
  "group/button inline-flex shrink-0 items-center justify-center gap-[7px] rounded-md border border-transparent font-semibold whitespace-nowrap no-underline transition-colors select-none disabled:pointer-events-none disabled:opacity-60 [&_ng-icon]:pointer-events-none [&_ng-icon]:shrink-0 [&_ng-icon:not([class*='text-'])]:text-[length:--spacing(4)]",
  {
    variants: {
      variant: {
        default:
          'bg-primary text-primary-foreground border-primary hover:border-neutral-700 hover:bg-neutral-700',
        outline: 'border-input bg-background hover:bg-accent aria-expanded:bg-accent',
        secondary: 'bg-secondary text-secondary-foreground hover:bg-neutral-200',
        ghost:
          'text-neutral-700 hover:bg-accent hover:text-foreground aria-expanded:bg-accent aria-expanded:border-border',
        // A dangerous action, offered next to others
        'destructive-outline': 'text-destructive bg-background border-red-300 hover:bg-red-50',
        // The button that does it, in a dialog
        destructive:
          'bg-destructive border-destructive text-white hover:border-red-800 hover:bg-red-800',
        link: 'underline underline-offset-[3px]',
      },
      size: {
        default: 'h-10 px-3.5 text-sm',
        xs: 'h-7 px-2 text-xs',
        sm: "h-8 px-2.5 text-[13px] [&_ng-icon:not([class*='text-'])]:text-[length:--spacing(3.5)]",
        lg: 'h-11 px-4 text-sm',
        icon: 'size-10',
        'icon-xs': 'size-7',
        'icon-sm': 'size-8',
        'icon-lg': 'size-11',
      },
    },
    defaultVariants: {
      variant: 'default',
      size: 'default',
    },
  },
);

export type ButtonVariants = VariantProps<typeof buttonVariants>;

@Directive({
  selector: 'button[hlmBtn], a[hlmBtn]',
  exportAs: 'hlmBtn',
  hostDirectives: [{ directive: BrnButton, inputs: ['disabled'] }],
  host: { 'data-slot': 'button' },
})
export class HlmButton {
  private readonly _config = injectBrnButtonConfig();

  private readonly _additionalClasses = signal<ClassValue>('');

  public readonly variant = input<ButtonVariants['variant']>(this._config.variant);

  public readonly size = input<ButtonVariants['size']>(this._config.size);

  constructor() {
    classes(() => [
      buttonVariants({ variant: this.variant(), size: this.size() }),
      this._additionalClasses(),
    ]);
  }

  setClass(classes: string): void {
    this._additionalClasses.set(classes);
  }
}
