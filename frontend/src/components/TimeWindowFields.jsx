/** Start/end inputs in the user's local time. Values are datetime-local strings. */
export function TimeWindowFields({ start, end, onChange, idPrefix = 'window' }) {
  return (
    <fieldset className="window-fields">
      <legend>Booking time window (optional)</legend>
      <label htmlFor={`${idPrefix}-start`}>
        Start
        <input
          id={`${idPrefix}-start`}
          type="datetime-local"
          value={start}
          onChange={(event) => onChange({ start: event.target.value, end })}
        />
      </label>
      <label htmlFor={`${idPrefix}-end`}>
        End
        <input
          id={`${idPrefix}-end`}
          type="datetime-local"
          value={end}
          onChange={(event) => onChange({ start, end: event.target.value })}
        />
      </label>
    </fieldset>
  )
}
