import { Directive } from '@angular/core';
import { classes } from '@spartan-ng/helm/utils';

@Directive({
  selector: 'div[hlmSidebarGroupLabel], button[hlmSidebarGroupLabel]',
  exportAs: 'hlmSidebarGroupLabel',
  host: {
    'data-slot': 'sidebar-group-label',
    'data-sidebar': 'group-label',
  },
})
export class HlmSidebarGroupLabel {
  constructor() {
    classes(
      () =>
        'caps mb-1.5 flex h-4 shrink-0 items-center px-2.5 transition-[margin,opacity] duration-200 ease-linear group-data-[collapsible=icon]:-mt-4 group-data-[collapsible=icon]:opacity-0',
    );
  }
}
