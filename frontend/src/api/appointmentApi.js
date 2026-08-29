import client from './client'

const BASE = '/api/v1'

/**
 * The browser's IANA zone, e.g. "Asia/Kolkata".
 *
 * The backend stores instants in UTC, so it needs to know which zone a calendar
 * date refers to before it can decide which slots fall "on" that date. Sending the
 * viewer's zone is what makes the grid show the day they actually mean.
 */
export const browserTimeZone = () =>
  Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'

export const providerApi = {
  list: async () => (await client.get(`${BASE}/providers`)).data,
  get: async (providerId) => (await client.get(`${BASE}/providers/${providerId}`)).data,
}

export const userApi = {
  list: async () => (await client.get(`${BASE}/users`)).data,

  /** Creates the user, or returns the existing one with the same email. */
  register: async ({ name, email, phone }) =>
    (await client.post(`${BASE}/users`, { name, email, phone: phone || null })).data,

  appointments: async (userId) =>
    (await client.get(`${BASE}/users/${userId}/appointments`)).data,
}

export const appointmentApi = {
  /** Bookable slots only. */
  available: async (providerId, date, zoneId = browserTimeZone()) =>
    (
      await client.get(`${BASE}/appointments/available`, {
        params: { providerId, date, zoneId },
      })
    ).data,

  /** Every slot on the day, so the grid can render booked and cancelled states. */
  schedule: async (providerId, date, zoneId = browserTimeZone()) =>
    (
      await client.get(`${BASE}/appointments/schedule`, {
        params: { providerId, date, zoneId },
      })
    ).data,

  book: async (slotId, userId) =>
    (await client.post(`${BASE}/appointments/book`, { slotId, userId })).data,

  cancel: async (slotId) =>
    (await client.post(`${BASE}/appointments/cancel/${slotId}`)).data,
}
