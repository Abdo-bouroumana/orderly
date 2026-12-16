import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { Router } from '@angular/router';
import { App } from './app';
import { appConfig } from './app.config';
import { employee, nextRequest, tokens } from './core/auth/testing';
import { eventually } from './testing';

/** The real configuration: after a reload, the session comes back before the first page. */
describe('App', () => {
  // The test browser (jsdom) doesn't have it
  beforeEach(() =>
    vi.stubGlobal('matchMedia', () => ({
      matches: false,
      addEventListener: () => undefined,
      removeEventListener: () => undefined,
    })),
  );
  afterEach(() => vi.unstubAllGlobals());

  it('restores the session, then opens the home page', async () => {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    (await nextRequest(http, '/api/auth/refresh')).flush(tokens('token'));
    const me = await nextRequest(http, '/api/me');
    expect(me.request.headers.get('Authorization')).toBe('Bearer token');
    me.flush(employee);
    await TestBed.inject(ApplicationRef).whenStable();

    const app = TestBed.createComponent(App);
    TestBed.inject(Router).initialNavigation(); // a real start does this by itself
    await eventually(() => expect(app.nativeElement.textContent).toContain('Ali Benali'));
    expect(TestBed.inject(Title).getTitle()).toBe('My orders · GestionApp');
  });
});
