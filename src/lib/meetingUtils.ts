import { Meeting } from '../types';

/**
 * Parses a meeting's date and time into JavaScript Date objects for start and end times.
 * Supports date formats like "YYYY-MM-DD" or ISO strings, and time ranges like "18:00 - 20:30" or single times "18:00".
 */
export function parseMeetingDateTime(meeting: { date?: string; time?: string }): { startDate: Date; endDate: Date } | null {
  if (!meeting || !meeting.date) return null;

  const dateStr = meeting.date.includes('T') ? meeting.date.split('T')[0] : meeting.date.trim();
  const dateParts = dateStr.split('-');
  if (dateParts.length < 3) return null;

  const year = parseInt(dateParts[0], 10);
  const month = parseInt(dateParts[1], 10) - 1; // 0-indexed month
  const day = parseInt(dateParts[2], 10);

  if (isNaN(year) || isNaN(month) || isNaN(day)) return null;

  let startHour = 18;
  let startMinute = 0;
  let endHour = 21;
  let endMinute = 0;

  if (meeting.time && typeof meeting.time === 'string') {
    const timeMatches = meeting.time.match(/(\d{1,2}):(\d{2})/g);
    if (timeMatches && timeMatches.length > 0) {
      const [sh, sm] = timeMatches[0].split(':').map((n) => parseInt(n, 10));
      if (!isNaN(sh) && !isNaN(sm)) {
        startHour = sh;
        startMinute = sm;
      }
      if (timeMatches.length > 1) {
        const [eh, em] = timeMatches[1].split(':').map((n) => parseInt(n, 10));
        if (!isNaN(eh) && !isNaN(em)) {
          endHour = eh;
          endMinute = em;
        }
      } else {
        endHour = Math.min(23, startHour + 2);
        endMinute = startMinute;
      }
    }
  }

  const startDate = new Date(year, month, day, startHour, startMinute, 0, 0);
  const endDate = new Date(year, month, day, endHour, endMinute, 59, 999);

  return { startDate, endDate };
}

/**
 * Checks if a meeting is in the future relative to the given reference date (default: now).
 * A meeting is considered in the future if its start/end time hasn't passed yet.
 */
export function isMeetingInFuture(
  meeting: { date?: string; time?: string },
  referenceDate: Date = new Date()
): boolean {
  const parsed = parseMeetingDateTime(meeting);
  if (!parsed) return false;
  // If the meeting has ended, it has passed
  return parsed.endDate.getTime() >= referenceDate.getTime();
}

/**
 * Returns the timestamp of the start of the meeting for chronological sorting.
 */
export function getMeetingTimestamp(meeting: { date?: string; time?: string }): number {
  const parsed = parseMeetingDateTime(meeting);
  return parsed ? parsed.startDate.getTime() : Number.MAX_SAFE_INTEGER;
}

/**
 * Sorts an array of meetings strictly chronologically (earliest to latest).
 */
export function sortMeetingsChronologically(meetings: Meeting[]): Meeting[] {
  return [...meetings].sort((a, b) => getMeetingTimestamp(a) - getMeetingTimestamp(b));
}

/**
 * Returns only upcoming future meetings sorted from earliest to latest.
 */
export function getUpcomingMeetings(meetings: Meeting[], referenceDate: Date = new Date()): Meeting[] {
  return sortMeetingsChronologically(meetings.filter((m) => isMeetingInFuture(m, referenceDate)));
}

/**
 * Returns past meetings sorted from most recent past to oldest.
 */
export function getPastMeetings(meetings: Meeting[], referenceDate: Date = new Date()): Meeting[] {
  const past = meetings.filter((m) => !isMeetingInFuture(m, referenceDate));
  return past.sort((a, b) => getMeetingTimestamp(b) - getMeetingTimestamp(a));
}

/**
 * Finds the earliest upcoming meeting (strictly in the future).
 * Returns null if no future meetings exist.
 */
export function getEarliestUpcomingMeeting(
  meetings: Meeting[],
  referenceDate: Date = new Date()
): Meeting | null {
  const upcoming = getUpcomingMeetings(meetings, referenceDate);
  return upcoming.length > 0 ? upcoming[0] : null;
}

const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

/**
 * Checks if a meeting is within the 7-day pre-meeting RSVP window.
 * RSVP is open from exactly 7 days before the start time until the meeting starts.
 */
export function isRsvpWindowOpen(
  meeting: { date?: string; time?: string },
  referenceDate: Date = new Date()
): boolean {
  const parsed = parseMeetingDateTime(meeting);
  if (!parsed) return false;

  const nowTime = referenceDate.getTime();
  const startTime = parsed.startDate.getTime();
  const rsvpOpenTime = startTime - SEVEN_DAYS_MS;

  // Window is active from (startTime - 7 days) up to the start time of the meeting
  return nowTime >= rsvpOpenTime && nowTime <= startTime;
}

/**
 * Checks if a meeting is more than 7 days away from the start time.
 */
export function isMoreThan7DaysAway(
  meeting: { date?: string; time?: string },
  referenceDate: Date = new Date()
): boolean {
  const parsed = parseMeetingDateTime(meeting);
  if (!parsed) return false;

  const nowTime = referenceDate.getTime();
  const startTime = parsed.startDate.getTime();
  const rsvpOpenTime = startTime - SEVEN_DAYS_MS;

  return nowTime < rsvpOpenTime;
}

/**
 * Checks if a meeting has already started or ended.
 */
export function hasMeetingStarted(
  meeting: { date?: string; time?: string },
  referenceDate: Date = new Date()
): boolean {
  const parsed = parseMeetingDateTime(meeting);
  if (!parsed) return false;

  return referenceDate.getTime() > parsed.startDate.getTime();
}

/**
 * Returns all meetings that are currently within their 7-day RSVP window, sorted chronologically.
 */
export function getMeetingsInRsvpWindow(
  meetings: Meeting[],
  referenceDate: Date = new Date()
): Meeting[] {
  return sortMeetingsChronologically(
    meetings.filter((m) => isRsvpWindowOpen(m, referenceDate))
  );
}

/**
 * Returns all future meetings that are more than 7 days away (RSVP not yet open), sorted chronologically.
 */
export function getFutureMeetingsMoreThan7Days(
  meetings: Meeting[],
  referenceDate: Date = new Date()
): Meeting[] {
  return sortMeetingsChronologically(
    meetings.filter((m) => isMoreThan7DaysAway(m, referenceDate))
  );
}
