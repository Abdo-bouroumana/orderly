import { formatDate } from '@angular/common';
import { Pipe, PipeTransform } from '@angular/core';

export const day = (date: string): string => formatDate(date, 'MMM d, y', 'en-US');
export const dayAndTime = (date: string): string => formatDate(date, 'MMM d, y, h:mm a', 'en-US');
export const fullName = (person: { firstName: string; lastName: string }): string =>
  `${person.firstName} ${person.lastName}`;

/** Oct 6, 2026 (or — without a date) */
@Pipe({ name: 'day' })
export class DayPipe implements PipeTransform {
  transform(date: string | null): string {
    return date ? day(date) : '—';
  }
}

/** Oct 6, 2026, 9:15 AM */
@Pipe({ name: 'dayAndTime' })
export class DayAndTimePipe implements PipeTransform {
  transform(date: string | null): string {
    return date ? dayAndTime(date) : '—';
  }
}

@Pipe({ name: 'fullName' })
export class FullNamePipe implements PipeTransform {
  transform(person: { firstName: string; lastName: string }): string {
    return fullName(person);
  }
}

/** 5 min ago, 2 h ago, 3 days ago, then the date. */
export function timeAgo(date: string, now = Date.now()): string {
  const minutes = Math.floor((now - new Date(date).getTime()) / 60_000);
  if (minutes < 1) return 'Just now';
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} h ago`;
  const days = Math.floor(hours / 24);
  if (days < 7) return days === 1 ? '1 day ago' : `${days} days ago`;
  return day(date);
}
