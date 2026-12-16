import { SchemaPath, validate } from '@angular/forms/signals';

/**
 * The rules for a new password, the same as PasswordRules.java. The backend checks them
 * again: here, they only give the message before sending.
 */
export function newPasswordRules(
  paths: { password: SchemaPath<string>; confirmation: SchemaPath<string> },
  email: () => string | undefined,
): void {
  validate(paths.password, ({ value }) => {
    const message = newPasswordProblem(value(), email());
    return message ? { kind: 'password', message } : undefined;
  });
  validate(paths.confirmation, ({ value, valueOf }) =>
    value() === valueOf(paths.password)
      ? undefined
      : { kind: 'different', message: 'The two passwords are different.' },
  );
}

export function newPasswordProblem(password: string, email = ''): string | null {
  if (password.length < 8) return 'Password must be at least 8 characters.';
  if (password.length > 64) return 'Password must be at most 64 characters.';
  if (new TextEncoder().encode(password).length > 72) {
    return 'Password is too long: use fewer accented characters or emojis.';
  }
  if (password.trim().toLowerCase() === email.toLowerCase()) {
    return 'Password must be different from your email.';
  }
  return null;
}
