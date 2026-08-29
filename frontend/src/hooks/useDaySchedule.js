import { useCallback, useEffect, useRef, useState } from 'react'
import { appointmentApi } from '../api/appointmentApi'
import { toApiDate } from '../utils/datetime'

/**
 * Loads one provider's slots for one day.
 *
 * Provider and date can change quickly while the user clicks around, so each fetch
 * carries a sequence number and only the newest one is allowed to write to state.
 * Without that guard a slow earlier request can land last and repaint the grid with
 * the wrong day.
 */
export function useDaySchedule(providerId, date) {
  const [schedule, setSchedule] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const requestId = useRef(0)

  const load = useCallback(
    async ({ silent = false } = {}) => {
      if (!providerId || !date) {
        setSchedule(null)
        return
      }

      const currentRequest = ++requestId.current
      if (!silent) setLoading(true)
      setError(null)

      try {
        const data = await appointmentApi.schedule(providerId, toApiDate(date))
        if (currentRequest === requestId.current) setSchedule(data)
      } catch (err) {
        if (currentRequest === requestId.current) {
          setError(err)
          setSchedule(null)
        }
      } finally {
        if (currentRequest === requestId.current) setLoading(false)
      }
    },
    [providerId, date],
  )

  useEffect(() => {
    load()
  }, [load])

  return { schedule, loading, error, reload: load }
}
