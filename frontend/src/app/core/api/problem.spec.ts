import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { form } from '@angular/forms/signals';
import { toFormErrors } from './form-errors';
import { toProblem } from './problem';

const response = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

describe('API errors', () => {
  it('keeps what the API says', () => {
    const body = { status: 409, code: 'ORDER_NOT_EDITABLE', title: 'T', detail: 'D', errors: [] };
    expect(toProblem(response(409, body))).toEqual(body);
  });

  it('recognises an answer that is not from the API', () => {
    expect(toProblem(response(0, new ProgressEvent('error'))).code).toBe('UNREACHABLE');
    expect(toProblem(response(502, '<h1>Bad gateway</h1>')).code).toBe('UNREACHABLE');
    expect(toProblem(response(500, null)).code).toBe('UNREACHABLE');
  });

  it("doesn't hide a bug of the frontend", () => {
    expect(() => toProblem(new TypeError('oops'))).toThrow('oops');
  });

  it('puts each message under its field', () => {
    TestBed.runInInjectionContext(() => {
      const order = form(signal({ title: '', quantity: 1 }));
      const errors = [
        { field: 'title', message: 'Title is required.' },
        { field: 'unknown', message: 'Something else.' },
      ];
      const result = toFormErrors(response(400, { code: 'VALIDATION_FAILED', errors }), order);
      expect(result.map((e) => e.message)).toEqual(['Title is required.', 'Something else.']);
      expect(result[0].fieldTree).toBe(order.title);
      expect(result[1].fieldTree).toBeUndefined(); // shown on the form itself, not lost
    });
  });
});
