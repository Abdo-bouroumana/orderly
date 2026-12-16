import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { HlmToaster } from '@spartan-ng/helm/sonner';

@Component({
  selector: 'app-root',
  imports: [HlmToaster, RouterOutlet],
  template: `
    <router-outlet />
    <!-- The short messages that disappear by themselves: "Order cancelled." Loaded after the page. -->
    @defer (on idle) {
      <hlm-toaster [style]="dark" [duration]="5000" closeButton />
    }
  `,
})
export class App {
  protected readonly dark = {
    '--normal-bg': 'var(--primary)',
    '--normal-text': 'var(--primary-foreground)',
    '--normal-border': 'var(--primary)',
    '--border-radius': 'var(--radius)',
  };
}
