const dateTimeFormat = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'medium' })

export function formatDateTime(isoString) {
  return isoString ? dateTimeFormat.format(new Date(isoString)) : '-'
}

/** 75 -> "1 min 15 s" */
export function formatDuration(totalSeconds) {
  if (totalSeconds === null || totalSeconds === undefined) return '-'
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  const parts = []
  if (hours) parts.push(`${hours} h`)
  if (hours || minutes) parts.push(`${minutes} min`)
  parts.push(`${seconds} s`)
  return parts.join(' ')
}

export function formatEnergy(kwh) {
  return kwh === null || kwh === undefined ? '-' : `${Number(kwh).toFixed(3)} kWh`
}

export function formatMoney(amount, currency) {
  if (amount === null || amount === undefined) return '-'
  try {
    return new Intl.NumberFormat('en-GB', { style: 'currency', currency, minimumFractionDigits: 2 }).format(amount)
  } catch {
    return `${Number(amount).toFixed(2)} ${currency}`
  }
}

export function formatPrice(pricePerKwh, currency) {
  return pricePerKwh === null || pricePerKwh === undefined ? '-' : `${formatMoney(pricePerKwh, currency)} / kWh`
}
