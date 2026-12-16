import { toast } from '@spartan-ng/brain/sonner';
import { toProblem } from './problem';

/**
 * For the actions done at once, without a dialog: says how it went in a short message.
 * A refusal (409, 404) often means that someone else acted a moment before, so true =
 * "something may have changed: reload". false only when the server didn't answer.
 */
export async function runAction(action: () => Promise<unknown>, done: string): Promise<boolean> {
  try {
    await action();
    toast.success(done);
    return true;
  } catch (error) {
    const problem = toProblem(error);
    toast.error(problem.detail);
    return problem.code !== 'UNREACHABLE';
  }
}
