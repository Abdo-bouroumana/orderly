import { Location } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth-interceptor';
import { AuthStore } from './core/auth/auth-store';
import { tokens } from './core/auth/testing';
import { provideAppIcons } from './core/icons';
import { OrderDetails, OrderSummary } from './core/models/order.model';
import { Page } from './core/models/page.model';
import { UserProfile } from './core/models/user.model';

// These tests load whole pages: on a busy computer, 5 seconds (the default) can be too short
vi.setConfig({ testTimeout: 20_000 });

/** The real app (routes, guards, pages), with a server whose answers the test writes. */
export class TestApp {
  readonly http = TestBed.inject(HttpTestingController);

  private constructor(private readonly harness: RouterTestingHarness) {}

  static async start(user?: UserProfile): Promise<TestApp> {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter(routes, withComponentInputBinding()),
        provideAppIcons(),
      ],
    });
    const app = new TestApp(await RouterTestingHarness.create());
    if (user) {
      const done = TestBed.inject(AuthStore).login({ email: user.email, password: 'secret' });
      app.http.expectOne('/api/auth/login').flush({ ...tokens('token'), user });
      await done;
    }
    return app;
  }

  /** Opens an address, and resolves to the one where we really arrive. */
  async open(url: string): Promise<string> {
    await this.harness.navigateByUrl(url);
    return this.url;
  }

  get url(): string {
    return TestBed.inject(Location).path();
  }

  /** The whole page, dialogs included. */
  get text(): string {
    return document.body.textContent.replace(/\s+/g, ' ');
  }

  /** Waits for a request, and checks nothing else about it. */
  request(method: string, url: string): Promise<TestRequest> {
    return eventually(() => this.http.expectOne((r) => r.method === method && r.url === url));
  }

  async sees(text: string): Promise<void> {
    await eventually(() => expect(this.text).toContain(text));
  }

  /** Clicks a button or a link by its text (the last one: a dialog is above the page). */
  async click(text: string): Promise<void> {
    const target = await eventually(() => {
      const all = [...document.querySelectorAll<HTMLElement>('button, a, [role=option]')];
      const found = all.filter((element) => element.textContent.trim() === text).at(-1);
      if (!found) throw new Error(`No button "${text}"`);
      return found;
    });
    target.click();
    await aMoment();
  }

  async type(id: string, value: string): Promise<void> {
    const field = await eventually(() => {
      const found = document.getElementById(id) as HTMLInputElement | null;
      if (!found) throw new Error(`No field "${id}"`);
      return found;
    });
    field.value = value;
    field.dispatchEvent(new Event('input', { bubbles: true }));
    await aMoment();
  }
}

/**
 * Lets Angular react to what was just done. Not whenStable(): it would wait for the answer
 * to the request that a click has just sent, which the test hasn't written yet.
 */
const aMoment = () => new Promise((resolve) => setTimeout(resolve, 20));

/** Tries again until it works. Generous, because a page may be loading for the first time. */
export const eventually = <T>(attempt: () => T): Promise<T> =>
  vi.waitFor(attempt, { timeout: 8000, interval: 10 }) as Promise<T>;

export function pageOf<T>(content: T[], totalElements = content.length, page = 0): Page<T> {
  return { content, page, size: 20, totalElements, totalPages: Math.ceil(totalElements / 20) };
}

const ali = { id: 12, firstName: 'Ali', lastName: 'Benali' };

export const chair: OrderSummary = {
  id: 42,
  title: 'Office chair',
  type: 'PRODUCT',
  quantity: 2,
  status: 'PENDING',
  owner: ali,
  createdAt: '2026-10-01T09:15:00Z',
  hasPendingReturn: false,
  allowedActions: ['EDIT', 'CANCEL'],
};

export const chairDetails: OrderDetails = {
  id: 42,
  title: 'Office chair',
  type: 'PRODUCT',
  quantity: 2,
  status: 'PENDING',
  owner: ali,
  createdBy: ali,
  comment: 'Current chairs are broken.',
  createdAt: '2026-10-01T09:15:00Z',
  updatedAt: '2026-10-01T09:15:00Z',
  deliveredAt: null,
  returnWindowEndsAt: null,
  cancelledAt: null,
  cancelledBy: null,
  cancelReason: null,
  returnRequests: [],
  history: [],
  allowedActions: ['EDIT', 'CANCEL'],
};
