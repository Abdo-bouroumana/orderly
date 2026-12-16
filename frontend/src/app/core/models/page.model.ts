/** One page of a list (api-contract.md, section 1.5). Pages start at 0. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
