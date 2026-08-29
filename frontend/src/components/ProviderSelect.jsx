export default function ProviderSelect({ providers, selectedId, onChange, disabled }) {
  return (
    <div className="w-full sm:max-w-xs">
      <label htmlFor="provider" className="label">
        Provider
      </label>
      <select
        id="provider"
        className="input appearance-none bg-[length:1.25rem] bg-[right_0.75rem_center] bg-no-repeat pr-10"
        style={{
          backgroundImage:
            "url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E\")",
        }}
        value={selectedId ?? ''}
        disabled={disabled || providers.length === 0}
        onChange={(event) => onChange(Number(event.target.value))}
      >
        {providers.length === 0 && <option value="">No providers available</option>}
        {providers.map((provider) => (
          <option key={provider.id} value={provider.id}>
            {provider.name} — {provider.specialization}
          </option>
        ))}
      </select>
    </div>
  )
}
