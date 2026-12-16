import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { toast } from '@spartan-ng/brain/sonner';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmDropdownMenuImports } from '@spartan-ng/helm/dropdown-menu';
import { HlmSidebarImports, HlmSidebarService } from '@spartan-ng/helm/sidebar';
import { toProblem } from '../core/api/problem';
import { AuthStore } from '../core/auth/auth-store';
import { PageTrail } from '../core/page-trail';
import { NotificationBell } from '../features/notifications/notification-bell';
import { Initials } from '../shared/ui/initials';

const MY_SPACE = {
  title: 'My space',
  links: [
    { url: '/my/orders', label: 'My orders', icon: 'lucidePackage' },
    { url: '/my/return-requests', label: 'My return requests', icon: 'lucideUndo2' },
  ],
};
const ADMINISTRATION = {
  title: 'Administration',
  links: [
    { url: '/admin/dashboard', label: 'Dashboard', icon: 'lucideLayoutDashboard' },
    { url: '/admin/users', label: 'Users', icon: 'lucideUsers' },
    { url: '/admin/orders', label: 'Orders', icon: 'lucideClipboardList' },
    { url: '/admin/return-requests', label: 'Return requests', icon: 'lucideUndo2' },
    { url: '/admin/audit-log', label: 'Audit log', icon: 'lucideScrollText' },
  ],
};

/** The frame around every page of a logged-in user: menu, breadcrumb, bell, account. */
@Component({
  selector: 'app-shell',
  imports: [
    HlmButton,
    HlmDropdownMenuImports,
    HlmSidebarImports,
    Initials,
    NgIcon,
    NotificationBell,
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
  ],
  templateUrl: './shell.html',
})
export class Shell {
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthStore);
  protected readonly sidebar = inject(HlmSidebarService);
  protected readonly crumbs = inject(PageTrail).crumbs;

  protected readonly sections = computed(() => {
    const user = this.auth.user();
    return [
      ...(user?.founder ? [] : [MY_SPACE]), // the founder never has orders
      ...(user?.role === 'ADMIN' ? [ADMINISTRATION] : []),
    ];
  });

  protected async logout(): Promise<void> {
    try {
      await this.auth.logout();
      await this.router.navigateByUrl('/login');
    } catch (error) {
      // Must be noticed: on a shared computer, the next person would be logged in
      toast.error(`You are still signed in. ${toProblem(error).detail}`, { duration: 10_000 });
    }
  }
}
