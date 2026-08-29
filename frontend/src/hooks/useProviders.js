import { useCallback, useEffect, useState } from 'react'
import { providerApi } from '../api/appointmentApi'

/**
 * Loads the provider list once and auto-selects the first one so the dashboard
 * has something to render on arrival.
 */
export function useProviders() {
  const [providers, setProviders] = useState([])
  const [selectedId, setSelectedId] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await providerApi.list()
      setProviders(data)
      setSelectedId((current) => current ?? (data.length > 0 ? data[0].id : null))
    } catch (err) {
      setError(err)
      setProviders([])
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const selected = providers.find((provider) => provider.id === selectedId) ?? null

  return { providers, selected, selectedId, setSelectedId, loading, error, reload: load }
}
