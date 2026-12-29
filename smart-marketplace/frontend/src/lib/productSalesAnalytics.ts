export type SalesPeriodPreset =
  | 'TODAY'
  | 'LAST_7_DAYS'
  | 'LAST_30_DAYS'
  | 'LAST_90_DAYS'
  | 'THIS_YEAR'
  | 'CUSTOM'

export type DateRange = {
  fromDate: string
  toDate: string
}

function localDateKey(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function getSalesDateRange(preset: SalesPeriodPreset, now = new Date()): DateRange {
  const end = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  const start = new Date(end)

  switch (preset) {
    case 'TODAY':
      break
    case 'LAST_7_DAYS':
      start.setDate(start.getDate() - 6)
      break
    case 'LAST_30_DAYS':
      start.setDate(start.getDate() - 29)
      break
    case 'LAST_90_DAYS':
      start.setDate(start.getDate() - 89)
      break
    case 'THIS_YEAR':
      start.setMonth(0, 1)
      break
    case 'CUSTOM':
      return { fromDate: localDateKey(start), toDate: localDateKey(end) }
  }

  return { fromDate: localDateKey(start), toDate: localDateKey(end) }
}
