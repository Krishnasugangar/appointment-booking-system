import { addDays, startOfDay, subDays } from 'date-fns'
import {
  formatLongDate,
  isSameCalendarDay,
  relativeDayLabel,
  toApiDate,
} from '../utils/datetime'

const STRIP_LENGTH = 7

/**
 * A native date input for jumping anywhere, plus a week strip for the common case
 * of "some day soon". Past dates are blocked at the input, since the API rejects
 * them anyway.
 */
export default function DatePicker({ value, onChange, disabled }) {
  const today = startOfDay(new Date())
  const stripStart = value < today ? today : value
  const days = Array.from({ length: STRIP_LENGTH }, (_, index) => addDays(startOfDay(stripStart), index))
  const canGoBack = !isSameCalendarDay(value, today) && value > today

  return (
    <div className="w-full">
      <div className="flex flex-col gap-1.5 sm:flex-row sm:items-end sm:justify-between">
        <div className="w-full sm:max-w-[14rem]">
          <label htmlFor="date" className="label">
            Date
          </label>
          <input
            id="date"
            type="date"
            className="input"
            disabled={disabled}
            value={toApiDate(value)}
            min={toApiDate(today)}
            onChange={(event) => {
              // An empty or half-typed value parses to Invalid Date; ignore it and
              // keep the current selection rather than blanking the grid.
              const parsed = new Date(`${event.target.value}T00:00:00`)
              if (!Number.isNaN(parsed.getTime())) onChange(startOfDay(parsed))
            }}
          />
        </div>

        <p className="text-sm font-medium text-slate-600 sm:pb-2.5">{formatLongDate(value)}</p>
      </div>

      <div className="mt-4 flex items-center gap-2">
        <button
          type="button"
          className="btn-secondary !px-2.5"
          aria-label="Previous day"
          disabled={disabled || !canGoBack}
          onClick={() => onChange(subDays(value, 1))}
        >
          <Chevron direction="left" />
        </button>

        <div className="flex flex-1 gap-2 overflow-x-auto pb-1">
          {days.map((day) => {
            const active = isSameCalendarDay(day, value)
            return (
              <button
                key={day.toISOString()}
                type="button"
                disabled={disabled}
                onClick={() => onChange(day)}
                className={`flex min-w-[4.5rem] flex-col items-center rounded-xl border px-3 py-2 text-sm transition ${
                  active
                    ? 'border-brand-600 bg-brand-600 text-white shadow-sm'
                    : 'border-slate-200 bg-white text-slate-600 hover:border-brand-300 hover:text-brand-700'
                }`}
              >
                <span className="text-xs font-medium opacity-80">{relativeDayLabel(day)}</span>
                <span className="text-base font-semibold">{day.getDate()}</span>
              </button>
            )
          })}
        </div>

        <button
          type="button"
          className="btn-secondary !px-2.5"
          aria-label="Next day"
          disabled={disabled}
          onClick={() => onChange(addDays(value, 1))}
        >
          <Chevron direction="right" />
        </button>
      </div>
    </div>
  )
}

function Chevron({ direction }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      className="h-4 w-4"
      aria-hidden="true"
    >
      <polyline points={direction === 'left' ? '15 18 9 12 15 6' : '9 18 15 12 9 6'} />
    </svg>
  )
}
