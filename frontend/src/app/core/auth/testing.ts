import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { UserProfile } from '../models/user.model';
import { TokenResponse } from './auth.model';

/** Shared by the tests. */
export const employee: UserProfile = {
  id: 12,
  firstName: 'Ali',
  lastName: 'Benali',
  email: 'ali@company.com',
  role: 'USER',
  founder: false,
  createdAt: '2026-09-01T08:00:00Z',
  lastLoginAt: null,
};
export const admin: UserProfile = { ...employee, id: 3, firstName: 'Sara', role: 'ADMIN' };

export function tokens(accessToken: string): TokenResponse {
  return {
    accessToken,
    accessTokenExpiresAt: '2026-12-15T10:15:00Z',
    sessionExpiresAt: '2026-12-15T18:00:00Z',
  };
}

export const unauthorized = { status: 401, statusText: 'Unauthorized' };

/** Waits for a request that is sent a moment later (after a promise), then returns it. */
export function nextRequest(http: HttpTestingController, url: string): Promise<TestRequest> {
  return vi.waitFor(() => http.expectOne(url));
}
