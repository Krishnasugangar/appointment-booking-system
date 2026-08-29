import SlotCard from './SlotCard'

export default function SlotGrid({ schedule, loading, error, busySlotId, onBook, onCancel, onRetry }) {
  if (loading) return <SkeletonGrid />

  if (error) {
    return (
      <EmptyState
        tone="error"
        title="Could not load the schedule"
        body={error.message}
        action={
          <button type="button" className="btn-secondary" onClick={onRetry}>
            Try again
          </button>
        }
      />
    )
  }

  if (!schedule || schedule.slots.length === 0) {
    return (
      <EmptyState
        title="No slots on this day"
        body="This provider has nothing scheduled. Try another date or another provider."
      />
    )
  }

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-slate-600">
          <span className="font-semibold text-slate-900">{schedule.availableSlots}</span> of{' '}
          <span className="font-semibold text-slate-900">{schedule.totalSlots}</span> slots available
        </p>
        <Legend />
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
        {schedule.slots.map((slot) => (
          <SlotCard
            key={slot.id}
            slot={slot}
            busy={busySlotId === slot.id}
            onBook={onBook}
            onCancel={onCancel}
          />
        ))}
      </div>
    </div>
  )
}

function Legend() {
  const items = [
    { label: 'Available', className: 'bg-emerald-500' },
    { label: 'Booked', className: 'bg-amber-500' },
    { label: 'Cancelled', className: 'bg-slate-400' },
  ]

  return (
    <ul className="flex flex-wrap items-center gap-4">
      {items.map((item) => (
        <li key={item.label} className="flex items-center gap-1.5 text-xs font-medium text-slate-600">
          <span className={`h-2.5 w-2.5 rounded-full ${item.className}`} aria-hidden="true" />
          {item.label}
        </li>
      ))}
    </ul>
  )
}

function SkeletonGrid() {
  return (
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
      {Array.from({ length: 12 }).map((_, index) => (
        <div key={index} className="h-[5.5rem] animate-pulse rounded-xl border border-slate-200 bg-slate-100" />
      ))}
    </div>
  )
}

function EmptyState({ title, body, action, tone = 'neutral' }) {
  return (
    <div
      className={`flex flex-col items-center gap-3 rounded-xl border border-dashed px-6 py-14 text-center ${
        tone === 'error' ? 'border-rose-200 bg-rose-50/50' : 'border-slate-300 bg-slate-50/50'
      }`}
    >
      <p className={`text-sm font-semibold ${tone === 'error' ? 'text-rose-800' : 'text-slate-800'}`}>
        {title}
      </p>
      <p className="max-w-sm text-sm text-slate-500">{body}</p>
      {action}
    </div>
  )
}
