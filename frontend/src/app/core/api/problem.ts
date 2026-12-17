import { HttpErrorResponse } from '@angular/common/http';

/** The error codes of the API (api-contract.md, section 1.7). */
export type ErrorCode =
  | 'VALIDATION_FAILED'
  | 'INVALID_REQUEST'
  | 'INVALID_CREDENTIALS'
  | 'ACCOUNT_NOT_ACTIVE'
  | 'UNAUTHENTICATED'
  | 'ACCESS_DENIED'
  | 'OWN_ORDER'
  | 'OWN_ACCOUNT'
  | 'FOUNDER_PROTECTED'
  | 'FOUNDER_HAS_NO_ORDERS'
  | 'NOT_FOUND'
  | 'EMAIL_ALREADY_USED'
  | 'INVALID_TOKEN'
  | 'WRONG_CURRENT_PASSWORD'
  | 'INVALID_STATUS_TRANSITION'
  | 'ORDER_NOT_EDITABLE'
  | 'RETURN_NOT_ALLOWED'
  | 'RETURN_WINDOW_CLOSED'
  | 'RETURN_ALREADY_PENDING'
  | 'RETURN_ALREADY_ACCEPTED'
  | 'USER_NOT_ACTIVE'
  | 'INTERNAL_ERROR';

/** Every error of the API has this shape. */
export interface Problem {
  status: number;
  /** UNREACHABLE is ours: the API never answered, so there is no code from it. */
  code: ErrorCode | 'UNREACHABLE';
  title: string;
  detail: string;
  /** The invalid fields, for VALIDATION_FAILED. */
  errors: { field: string; message: string }[];
}

/**
 * Turns anything caught around an HTTP call into a Problem, so the rest of the app
 * handles one shape only. No "code" in the body means that the answer doesn't come from
 * our API: no network, or a proxy saying that the backend is down.
 */
export function toProblem(error: unknown): Problem {
  if (!(error instanceof HttpErrorResponse)) {
    throw error; // a bug in our own code: don't disguise it as a server problem
  }
  const body: Partial<Problem> | null = error.error;
  if (body?.code) {
    return {
      status: error.status,
      code: body.code,
      title: body.title ?? '',
      detail: body.detail ?? body.title ?? '',
      errors: body.errors ?? [],
    };
  }
  return {
    status: error.status,
    code: 'UNREACHABLE',
    title: 'Server unreachable',
    detail: "The server can't be reached. Please try again in a moment.",
    errors: [],
  };
}
