import { format, formatISO, isSameDay, isToday, isTomorrow, parseISO } from 'date-fns'

/**
 * The API speaks ISO-8601 UTC instants ("2026-09-01T09:30:00Z"). `parseISO` turns
 * one into a Date, which the browser then renders in the viewer's local zone -
 * so the conversion is handled for free as long as instants are never formatted
 * by hand.
 */
export const toDate = (isoInstant) => parseISO(isoInstant)

/** "09:30" in the viewer's local zone. */
export const formatTime = (isoInstant) => format(toDate(isoInstant), 'HH:mm')

/** "09:30 - 10:00" in the viewer's local zone. */
export const formatTimeRange = (startIso, endIso) =>
  `${formatTime(startIso)} - ${formatTime(endIso)}`

/** "Mon, 1 Sep 2026". */
export const formatLongDate = (date) => format(date, 'EEE, d MMM yyyy')

/** The `yyyy-MM-dd` string the API expects as its `date` parameter. */
export const toApiDate = (date) => formatISO(date, { representation: 'date' })

/** "Today" / "Tomorrow" / "Wed" for the date strip. */
export const relativeDayLabel = (date) => {
  if (isToday(date)) return 'Today'
  if (isTomorrow(date)) return 'Tomorrow'
  return format(date, 'EEE')
}

export const isSameCalendarDay = (a, b) => isSameDay(a, b)

/** Slots that have already started cannot be booked, whatever their status says. */
export const isPast = (isoInstant) => toDate(isoInstant).getTime() <= Date.now()

/** Human-readable zone label for the footer, e.g. "Asia/Kolkata (UTC+05:30)". */
export const describeTimeZone = () => {
  const zone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
  const offsetMinutes = -new Date().getTimezoneOffset()
  const sign = offsetMinutes >= 0 ? '+' : '-'
  const abs = Math.abs(offsetMinutes)
  const hh = String(Math.floor(abs / 60)).padStart(2, '0')
  const mm = String(abs % 60).padStart(2, '0')
  return `${zone} (UTC${sign}${hh}:${mm})`
}
