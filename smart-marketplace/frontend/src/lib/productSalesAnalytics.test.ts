import { describe, expect, it } from 'vitest'
import { getSalesDateRange } from './productSalesAnalytics'

describe('getSalesDateRange', () => {
  const now = new Date(2025, 0, 1, 16, 30)

  it('uses inclusive rolling ranges across year boundaries', () => {
    expect(getSalesDateRange('LAST_7_DAYS', now)).toEqual({
      fromDate: '2024-12-26',
      toDate: '2025-01-01',
    })
    expect(getSalesDateRange('LAST_30_DAYS', now)).toEqual({
      fromDate: '2024-12-03',
      toDate: '2025-01-01',
    })
    expect(getSalesDateRange('LAST_90_DAYS', now)).toEqual({
      fromDate: '2024-10-04',
      toDate: '2025-01-01',
    })
  })

  it('uses the local calendar day for today and the year preset', () => {
    expect(getSalesDateRange('TODAY', now)).toEqual({
      fromDate: '2025-01-01',
      toDate: '2025-01-01',
    })
    expect(getSalesDateRange('THIS_YEAR', now)).toEqual({
      fromDate: '2025-01-01',
      toDate: '2025-01-01',
    })
  })
})
