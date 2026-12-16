import { FieldTree, ValidationError } from '@angular/forms/signals';
import { toProblem } from './problem';

/**
 * What a form's submit action returns when the API refuses: each message goes under its
 * field, and a message about no particular field goes on the form itself.
 */
export function toFormErrors<T extends object>(
  error: unknown,
  form: FieldTree<T>,
): ValidationError.WithOptionalFieldTree[] {
  const problem = toProblem(error);
  if (problem.errors.length === 0) {
    return [{ kind: problem.code, message: problem.detail }];
  }
  const fields = form as unknown as Record<string, FieldTree<unknown> | undefined>;
  return problem.errors.map(({ field, message }) => ({
    kind: 'server',
    message,
    fieldTree: fields[field],
  }));
}
