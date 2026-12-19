import { Component } from '@angular/core';

/** The frame of the pages without a menu: the name of the app on one side, the content on the other. */
@Component({
  selector: 'app-visitor-page',
  host: { class: 'flex min-h-svh flex-col lg:flex-row' },
  template: `
    <aside
      class="bg-primary flex flex-col justify-between gap-5 px-6 py-8 text-white lg:w-[46.5%] lg:p-12"
    >
      <div class="flex items-center gap-3 text-lg font-semibold tracking-tight">
        <img
          src="/assets/logo-reverse.png"
          alt=""
          width="210"
          height="256"
          class="h-9 w-auto lg:h-11"
        />
        Orderly
      </div>
      <p
        class="max-w-[440px] text-xl leading-[1.3] font-semibold tracking-tight lg:text-4xl lg:leading-[1.15]"
      >
        Order products and services for your office.
      </p>
    </aside>
    <main class="flex flex-1 justify-center px-6 py-8 lg:items-center lg:py-12">
      <div class="flex w-full max-w-[380px] flex-col gap-7"><ng-content /></div>
    </main>
  `,
})
export class VisitorPage {}
