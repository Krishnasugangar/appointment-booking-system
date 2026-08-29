import axios from 'axios'

/**
 * Single axios instance for the whole app.
 *
 * With no VITE_API_BASE_URL set, requests go to the same origin and the Vite dev
 * proxy forwards /api to the Spring Boot server - so development needs no CORS.
 */
const client = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' },
})

/**
 * A network or parse failure carries no server payload, so every rejection is
 * normalised into the same shape the backend's ApiError uses. Components can then
 * read `error.code` and `error.message` without ever touching axios internals.
 */
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const apiError = error.response?.data

    if (apiError && typeof apiError === 'object' && apiError.code) {
      return Promise.reject({
        status: apiError.status ?? error.response.status,
        code: apiError.code,
        message: apiError.message || 'Request failed.',
        fieldErrors: apiError.fieldErrors ?? [],
      })
    }

    if (error.code === 'ECONNABORTED') {
      return Promise.reject({
        status: 0,
        code: 'TIMEOUT',
        message: 'The server took too long to respond. Please try again.',
        fieldErrors: [],
      })
    }

    if (!error.response) {
      return Promise.reject({
        status: 0,
        code: 'NETWORK_ERROR',
        message: 'Cannot reach the server. Is the backend running on port 8080?',
        fieldErrors: [],
      })
    }

    return Promise.reject({
      status: error.response.status,
      code: 'UNEXPECTED_ERROR',
      message: 'Something went wrong. Please try again.',
      fieldErrors: [],
    })
  },
)

export default client
