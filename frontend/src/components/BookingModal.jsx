import { useEffect, useRef, useState } from 'react'
import { userApi } from '../api/appointmentApi'
import { formatLongDate, formatTimeRange, toDate } from '../utils/datetime'

/**
 * Confirms a booking.
 *
 * The user can pick a saved profile or enter a new one. Registration is idempotent
 * on the server, so re-entering a known email reuses that account instead of
 * failing - which keeps the "just let me book" path to a single click.
 */
export default function BookingModal({ slot, providerName, onClose, onConfirm, submitting }) {
  const [mode, setMode] = useState('existing')
  const [users, setUsers] = useState([])
  const [selectedUserId, setSelectedUserId] = useState('')
  const [form, setForm] = useState({ name: '', email: '', phone: '' })
  const [formError, setFormError] = useState(null)
  const [loadingUsers, setLoadingUsers] = useState(true)
  const dialogRef = useRef(null)

  useEffect(() => {
    let cancelled = false

    userApi
      .list()
      .then((data) => {
        if (cancelled) return
        setUsers(data)
        if (data.length > 0) setSelectedUserId(String(data[0].id))
        else setMode('new')
      })
      .catch(() => {
        if (!cancelled) setMode('new')
      })
      .finally(() => {
        if (!cancelled) setLoadingUsers(false)
      })

    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) onClose()
    }
    document.addEventListener('keydown', onKeyDown)
    document.body.style.overflow = 'hidden'
    dialogRef.current?.focus()

    return () => {
      document.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = ''
    }
  }, [onClose, submitting])

  const submit = async (event) => {
    event.preventDefault()
    setFormError(null)

    try {
      if (mode === 'existing') {
        if (!selectedUserId) {
          setFormError('Select who this appointment is for.')
          return
        }
        await onConfirm(Number(selectedUserId))
        return
      }

      if (!form.name.trim()) {
        setFormError('Please enter your name.')
        return
      }
      if (!form.email.trim()) {
        setFormError('Please enter your email address.')
        return
      }

      const user = await userApi.register(form)
      await onConfirm(user.id)
    } catch (error) {
      setFormError(error.message || 'Could not complete the booking.')
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/50 p-0 backdrop-blur-sm animate-fade-in sm:items-center sm:p-4"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose()
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="booking-title"
        tabIndex={-1}
        className="w-full max-w-md rounded-t-2xl bg-white shadow-xl animate-scale-in sm:rounded-2xl"
      >
        <div className="border-b border-slate-200 px-6 py-5">
          <h2 id="booking-title" className="text-lg font-bold text-slate-900">
            Confirm your appointment
          </h2>
          <p className="mt-1 text-sm text-slate-500">{providerName}</p>

          <div className="mt-4 rounded-xl bg-brand-50 px-4 py-3">
            <p className="text-sm font-semibold text-brand-900">
              {formatLongDate(toDate(slot.startTime))}
            </p>
            <p className="text-sm text-brand-700">
              {formatTimeRange(slot.startTime, slot.endTime)} · {slot.durationMinutes} minutes
            </p>
          </div>
        </div>

        <form onSubmit={submit} className="px-6 py-5">
          <div className="mb-4 flex gap-2 rounded-xl bg-slate-100 p-1">
            <ModeTab active={mode === 'existing'} disabled={users.length === 0} onClick={() => setMode('existing')}>
              Saved profile
            </ModeTab>
            <ModeTab active={mode === 'new'} onClick={() => setMode('new')}>
              New details
            </ModeTab>
          </div>

          {mode === 'existing' ? (
            <div>
              <label htmlFor="user" className="label">
                Booking for
              </label>
              <select
                id="user"
                className="input"
                value={selectedUserId}
                disabled={loadingUsers || submitting}
                onChange={(event) => setSelectedUserId(event.target.value)}
              >
                {loadingUsers && <option value="">Loading…</option>}
                {users.map((user) => (
                  <option key={user.id} value={user.id}>
                    {user.name} ({user.email})
                  </option>
                ))}
              </select>
            </div>
          ) : (
            <div className="space-y-3">
              <div>
                <label htmlFor="name" className="label">
                  Full name
                </label>
                <input
                  id="name"
                  className="input"
                  placeholder="Priya Sharma"
                  autoComplete="name"
                  disabled={submitting}
                  value={form.name}
                  onChange={(event) => setForm({ ...form, name: event.target.value })}
                />
              </div>
              <div>
                <label htmlFor="email" className="label">
                  Email
                </label>
                <input
                  id="email"
                  type="email"
                  className="input"
                  placeholder="priya@example.com"
                  autoComplete="email"
                  disabled={submitting}
                  value={form.email}
                  onChange={(event) => setForm({ ...form, email: event.target.value })}
                />
              </div>
              <div>
                <label htmlFor="phone" className="label">
                  Phone <span className="font-normal text-slate-400">(optional)</span>
                </label>
                <input
                  id="phone"
                  className="input"
                  placeholder="+91-98000-12345"
                  autoComplete="tel"
                  disabled={submitting}
                  value={form.phone}
                  onChange={(event) => setForm({ ...form, phone: event.target.value })}
                />
              </div>
            </div>
          )}

          {formError && (
            <p role="alert" className="mt-3 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-700">
              {formError}
            </p>
          )}

          <div className="mt-6 flex gap-3">
            <button type="button" className="btn-secondary flex-1" disabled={submitting} onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn-primary flex-1" disabled={submitting}>
              {submitting ? 'Booking…' : 'Confirm booking'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

function ModeTab({ active, disabled, onClick, children }) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className={`flex-1 rounded-lg px-3 py-2 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${
        active ? 'bg-white text-brand-700 shadow-sm' : 'text-slate-500 hover:text-slate-700'
      }`}
    >
      {children}
    </button>
  )
}
