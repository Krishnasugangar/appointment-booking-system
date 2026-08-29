import { startOfDay } from 'date-fns'
import { useCallback, useState } from 'react'
import toast from 'react-hot-toast'
import { appointmentApi } from './api/appointmentApi'
import BookingModal from './components/BookingModal'
import DatePicker from './components/DatePicker'
import Header from './components/Header'
import ProviderSelect from './components/ProviderSelect'
import SlotGrid from './components/SlotGrid'
import { useDaySchedule } from './hooks/useDaySchedule'
import { useProviders } from './hooks/useProviders'
import { formatTime } from './utils/datetime'

export default function App() {
  const { providers, selected, selectedId, setSelectedId, loading: loadingProviders, error: providerError, reload: reloadProviders } =
    useProviders()

  const [date, setDate] = useState(() => startOfDay(new Date()))
  const { schedule, loading: loadingSchedule, error: scheduleError, reload: reloadSchedule } =
    useDaySchedule(selectedId, date)

  const [slotToBook, setSlotToBook] = useState(null)
  const [busySlotId, setBusySlotId] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  const confirmBooking = useCallback(
    async (userId) => {
      const slot = slotToBook
      setSubmitting(true)
      try {
        const booked = await appointmentApi.book(slot.id, userId)
        setSlotToBook(null)
        toast.success(`Booked ${formatTime(booked.startTime)} with ${booked.providerName}`)
        await reloadSchedule({ silent: true })
      } catch (error) {
        // SLOT_UNAVAILABLE means another request won the race for this slot. The
        // grid on screen is now stale, so refresh it before the user tries again.
        if (error.code === 'SLOT_UNAVAILABLE' || error.code === 'CONCURRENT_MODIFICATION') {
          setSlotToBook(null)
          toast.error(error.message || 'This slot was just booked by someone else.')
          await reloadSchedule({ silent: true })
          return
        }

        // Anything else (validation, past slot, missing record) is shown inside the
        // modal so the user can correct it without losing what they typed.
        throw error
      } finally {
        setSubmitting(false)
      }
    },
    [slotToBook, reloadSchedule],
  )

  const cancelBooking = useCallback(
    async (slot) => {
      setBusySlotId(slot.id)
      try {
        await appointmentApi.cancel(slot.id)
        toast.success(`Cancelled the ${formatTime(slot.startTime)} appointment`)
        await reloadSchedule({ silent: true })
      } catch (error) {
        toast.error(error.message || 'Could not cancel that appointment.')
        await reloadSchedule({ silent: true })
      } finally {
        setBusySlotId(null)
      }
    },
    [reloadSchedule],
  )

  return (
    <div className="min-h-screen">
      <Header />

      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <section className="card p-5 sm:p-6">
          <div className="flex flex-col gap-6 lg:flex-row lg:items-start">
            <ProviderSelect
              providers={providers}
              selectedId={selectedId}
              onChange={setSelectedId}
              disabled={loadingProviders}
            />
            <div className="hidden w-px self-stretch bg-slate-200 lg:block" />
            <DatePicker value={date} onChange={setDate} disabled={loadingProviders} />
          </div>

          {selected && (
            <p className="mt-5 border-t border-slate-100 pt-4 text-sm text-slate-500">
              <span className="font-medium text-slate-700">{selected.name}</span>
              {selected.bio ? ` — ${selected.bio}` : ''}
            </p>
          )}
        </section>

        <section className="mt-6">
          {providerError ? (
            <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-rose-200 bg-rose-50/50 px-6 py-14 text-center">
              <p className="text-sm font-semibold text-rose-800">Could not load providers</p>
              <p className="max-w-sm text-sm text-slate-500">{providerError.message}</p>
              <button type="button" className="btn-secondary" onClick={reloadProviders}>
                Try again
              </button>
            </div>
          ) : (
            <SlotGrid
              schedule={schedule}
              loading={loadingProviders || loadingSchedule}
              error={scheduleError}
              busySlotId={busySlotId}
              onBook={setSlotToBook}
              onCancel={cancelBooking}
              onRetry={reloadSchedule}
            />
          )}
        </section>

        <footer className="mt-12 border-t border-slate-200 pt-6 text-center text-xs text-slate-400">
          Spring Boot · MySQL · React · Tailwind — slots are stored in UTC and rendered in your local time.
        </footer>
      </main>

      {slotToBook && (
        <BookingModal
          slot={slotToBook}
          providerName={selected?.name ?? ''}
          submitting={submitting}
          onClose={() => setSlotToBook(null)}
          onConfirm={confirmBooking}
        />
      )}
    </div>
  )
}
