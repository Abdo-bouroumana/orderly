import { httpResource, HttpResourceRequest } from '@angular/common/http';
import { computed, linkedSignal, Signal } from '@angular/core';
import { Problem, toProblem } from './problem';

export interface ApiResource<T> {
  /** undefined = first load, or an error. */
  value: Signal<T | undefined>;
  problem: Signal<Problem | null>;
  isLoading: Signal<boolean>;
  reload: () => void;
}

/**
 * Reads from the API, again each time the request changes. While new data is loading, the
 * previous one stays: a list doesn't flash at each letter typed in a filter.
 */
export function apiResource<T>(
  request: () => string | HttpResourceRequest | undefined,
): ApiResource<T> {
  const resource = httpResource<T>(() => {
    const wanted = request();
    return typeof wanted === 'string' ? { url: wanted } : wanted;
  });
  const failed = computed(() => resource.status() === 'error');
  const value = linkedSignal<{ now: T | undefined; failed: boolean }, T | undefined>({
    source: () => ({
      now: resource.hasValue() ? (resource.value() as T) : undefined,
      failed: failed(),
    }),
    computation: (current, previous) =>
      current.failed ? undefined : (current.now ?? previous?.value),
  });
  return {
    value: value.asReadonly(),
    problem: computed(() => (failed() ? toProblem(resource.error()) : null)),
    isLoading: resource.isLoading,
    reload: () => void resource.reload(),
  };
}
