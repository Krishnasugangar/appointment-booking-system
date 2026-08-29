import { formatTime, formatTimeRange, isPast } from '../utils/datetime'

/**
 * One time block. Status drives both the styling and whether the card is
 * interactive, and colour is always paired with a text label so the states stay
 * distinguishable without relying on colour vision.
 */
export default function SlotCard({ slot, onBook, onCancel, busy }) {
  const past = isPast(slot.startTime)
  const bookable = slot.status === 'AVAILABLE' && !past

  const styles = {
    AVAILABLE: past
      ? 'border-slate-200 bg-slate-50 text-slate-400'
      : 'border-emerald-200 bg-emerald-50 text-emerald-900 hover:border-emerald-400 hover:bg-emerald-100 hover:shadow-sm cursor-pointer',
    BOOKED: 'border-amber-200 bg-amber-50 text-amber-900',
    CANCELLED: 'border-slate-200 bg-slate-50 text-slate-400',
  }[slot.status]

  const badge = {
    AVAILABLE: past
      ? { text: 'Passed', className: 'bg-slate-200 text-slate-600' }
      : { text: 'Available', className: 'bg-emerald-600 text-white' },
    BOOKED: { text: 'Booked', className: 'bg-amber-500 text-white' },
    CANCELLED: { text: 'Cancelled', className: 'bg-slate-400 text-white' },
  }[slot.status]

  return (
    <div
      role={bookable ? 'button' : undefined}
      tabIndex={bookable ? 0 : undefined}
      aria-disabled={!bookable}
      onClick={() => bookable && !busy && onBook(slot)}
      onKeyDown={(event) => {
        if (!bookable || busy) return
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault()
          onBook(slot)
        }
      }}
      className={`flex flex-col gap-2 rounded-xl border p-3 transition ${styles} ${
        busy ? 'pointer-events-none opacity-60' : ''
      }`}
    >
      <div className="flex items-start justify-between gap-2">
        <span className="text-base font-semibold tabular-nums">{formatTime(slot.startTime)}</span>
        <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide ${badge.className}`}>
          {badge.text}
        </span>
      </div>

      <span className="text-xs opacity-75">{formatTimeRange(slot.startTime, slot.endTime)}</span>

      {slot.status === 'BOOKED' && (
        <div className="mt-0.5 border-t border-amber-200 pt-2">
          <p className="truncate text-xs font-medium" title={slot.bookedBy?.email}>
            {slot.bookedBy?.name ?? 'Reserved'}
          </p>
          {!past && (
            <button
              type="button"
              className="mt-1.5 text-xs font-semibold text-rose-600 underline-offset-2 hover:underline"
              onClick={(event) => {
                event.stopPropagation()
                onCancel(slot)
              }}
            >
              Cancel booking
            </button>
          )}
        </div>
      )}

      {slot.status === 'CANCELLED' && (
        <span className="text-xs italic opacity-75">Not available</span>
      )}
    </div>
  )
}
