export const CONNECTOR_TYPES = ['TYPE_2', 'CCS2', 'CHADEMO']
export const POINT_STATUSES = ['AVAILABLE', 'OUT_OF_ORDER']

const CONNECTOR_LABELS = { TYPE_2: 'Type 2', CCS2: 'CCS2', CHADEMO: 'CHAdeMO' }
const STATUS_LABELS = { AVAILABLE: 'Operational', OUT_OF_ORDER: 'Out of order' }

export function connectorLabel(type) {
  return CONNECTOR_LABELS[type] || type
}

export function statusLabel(status) {
  return STATUS_LABELS[status] || status
}

export function formatPower(powerKw) {
  return `${Number(powerKw).toLocaleString('en-US', { maximumFractionDigits: 1 })} kW`
}

export function formatPricePerKwh(price, currency) {
  try {
    const amount = new Intl.NumberFormat('en-US', { style: 'currency', currency, minimumFractionDigits: 2 })
      .format(Number(price))
    return `${amount} / kWh`
  } catch {
    return `${Number(price).toFixed(2)} ${currency} / kWh`
  }
}
