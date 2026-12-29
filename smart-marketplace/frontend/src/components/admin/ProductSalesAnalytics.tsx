import { FormEvent, useEffect, useState } from 'react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ComposedChart,
  Legend,
  Line,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { api } from '../../api/client'
import { DateRange, getSalesDateRange, SalesPeriodPreset } from '../../lib/productSalesAnalytics'

type Summary = {
  totalProductsSold: number
  totalRevenue: number
  totalOrders: number
  averageOrderValue: number
  purchasingCustomers: number
  distinctProducts: number
}

type TrendPoint = {
  date: string
  revenue: number
  quantitySold: number
}

type ProductMetric = {
  productId: number
  productName: string
  imageUrl: string | null
  categoryId: number
  categoryName: string
  sellerId: number
  sellerName: string
  quantitySold: number
  revenue: number
  orderCount: number
  salesShare: number
}

type CategoryMetric = {
  categoryId: number
  categoryName: string
  quantitySold: number
  revenue: number
  orderCount: number
}

type SellerMetric = {
  sellerId: number
  sellerName: string
  quantitySold: number
  revenue: number
  orderCount: number
  distinctProducts: number
}

type StatusMetric = {
  status: string
  orderCount: number
}

type PurchaseRow = {
  orderItemId: number
  orderId: number
  productId: number
  productName: string
  imageUrl: string | null
  categoryName: string
  customerName: string
  customerEmail: string
  sellerName: string
  quantity: number
  unitPrice: number
  totalAmount: number
  currency: string
  purchasedAt: string
  orderStatus: string
  paymentStatus: string | null
}

type FilterOption = {
  id: number
  name: string
}

type Page<T> = {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

type ProductSalesResponse = {
  summary: Summary
  salesTrend: TrendPoint[]
  topProductsByQuantity: ProductMetric[]
  topProductsByRevenue: ProductMetric[]
  bestSellers: Page<ProductMetric>
  salesByCategory: CategoryMetric[]
  salesBySeller: SellerMetric[]
  orderStatusDistribution: StatusMetric[]
  purchaseHistory: Page<PurchaseRow>
  categories: FilterOption[]
  sellers: FilterOption[]
  trendGranularity: 'DAY' | 'MONTH'
}

const integer = new Intl.NumberFormat('fr-FR')
const chartColors = ['#58764f', '#8aa27c', '#c19a5b', '#65748b', '#b86b5b', '#6b9b9b', '#9c7ab8', '#bd8d56', '#607d8b', '#87916e']

function formatMoney(value: number, currency = 'EUR') {
  return new Intl.NumberFormat('fr-FR', { style: 'currency', currency, maximumFractionDigits: 2 }).format(value)
}

function formatPurchaseDate(value: string) {
  return new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}

function requestError(error: unknown) {
  if (typeof error === 'object' && error !== null && 'response' in error) {
    const response = (error as { response?: { status?: number; data?: { message?: string } } }).response
    return response?.data?.message
      ?? (response?.status ? `Impossible de charger les analyses (HTTP ${response.status})` : 'Impossible de joindre le serveur')
  }
  return error instanceof Error ? error.message : 'Impossible de charger les analyses'
}

function ProductThumbnail({ src, name }: { src: string | null; name: string }) {
  return src
    ? <img src={src} alt="" className="h-11 w-11 rounded-xl object-cover" />
    : <span aria-hidden="true" className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#edf1e8] font-bold text-[#58764f]">{name.slice(0, 1).toUpperCase()}</span>
}

function MetricChart({ title, data, dataKey, color, valueLabel }: {
  title: string
  data: Array<Record<string, string | number>>
  dataKey: string
  color: string
  valueLabel: string
}) {
  return (
    <article className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <h3 className="mb-4 text-base font-bold text-slate-800">{title}</h3>
      {data.length === 0 ? <p className="py-12 text-center text-sm text-slate-500">Aucune vente sur cette période</p> : (
        <div className="h-72">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={data} layout="vertical" margin={{ left: 8, right: 18 }}>
              <CartesianGrid strokeDasharray="3 3" horizontal={false} />
              <XAxis type="number" tick={{ fontSize: 11 }} />
              <YAxis type="category" dataKey="name" width={112} tick={{ fontSize: 11 }} />
              <Tooltip formatter={(value: number) => [valueLabel === '€' ? formatMoney(value) : integer.format(value), valueLabel]} />
              <Bar dataKey={dataKey} fill={color} radius={[0, 6, 6, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </article>
  )
}

export default function ProductSalesAnalytics() {
  const initialRange = getSalesDateRange('LAST_7_DAYS')
  const [preset, setPreset] = useState<SalesPeriodPreset>('LAST_7_DAYS')
  const [fromDate, setFromDate] = useState(initialRange.fromDate)
  const [toDate, setToDate] = useState(initialRange.toDate)
  const [categoryId, setCategoryId] = useState('')
  const [sellerId, setSellerId] = useState('')
  const [orderStatus, setOrderStatus] = useState('')
  const [paymentStatus, setPaymentStatus] = useState('')
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [sortBy, setSortBy] = useState<'revenue' | 'quantity'>('revenue')
  const [bestSellersPage, setBestSellersPage] = useState(0)
  const [historyPage, setHistoryPage] = useState(0)
  const [data, setData] = useState<ProductSalesResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [reloadCount, setReloadCount] = useState(0)

  useEffect(() => {
    if (!fromDate || !toDate || fromDate > toDate) {
      setLoading(false)
      setData(null)
      setError('La date de début doit précéder ou égaler la date de fin.')
      return
    }

    let active = true
    setLoading(true)
    setError('')
    api.get<ProductSalesResponse>('/admin/analytics/product-sales', {
      params: {
        fromDate,
        toDate,
        ...(categoryId ? { categoryId } : {}),
        ...(sellerId ? { sellerId } : {}),
        ...(search ? { search } : {}),
        ...(orderStatus ? { orderStatus } : {}),
        ...(paymentStatus ? { paymentStatus } : {}),
        sortBy,
        bestSellersPage,
        historyPage,
      },
    }).then(response => {
      if (active) setData(response.data)
    }).catch(requestFailure => {
      if (active) {
        setData(null)
        setError(requestError(requestFailure))
      }
    }).finally(() => {
      if (active) setLoading(false)
    })

    return () => { active = false }
  }, [fromDate, toDate, categoryId, sellerId, search, sortBy, bestSellersPage, historyPage, orderStatus, paymentStatus, reloadCount])

  function choosePreset(value: SalesPeriodPreset) {
    setPreset(value)
    if (value !== 'CUSTOM') {
      const range: DateRange = getSalesDateRange(value)
      setFromDate(range.fromDate)
      setToDate(range.toDate)
    }
    setBestSellersPage(0)
    setHistoryPage(0)
  }

  function submitSearch(event: FormEvent) {
    event.preventDefault()
    setSearch(searchInput.trim())
    setBestSellersPage(0)
    setHistoryPage(0)
  }

  const summary = data?.summary
  const kpis = [
    { title: 'Produits vendus', value: summary ? integer.format(summary.totalProductsSold) : '—', detail: 'Unités achetées' },
    { title: 'Chiffre d’affaires', value: summary ? formatMoney(summary.totalRevenue) : '—', detail: 'Prix historiques des articles' },
    { title: 'Commandes', value: summary ? integer.format(summary.totalOrders) : '—', detail: 'Payées, expédiées ou livrées' },
    { title: 'Panier moyen', value: summary ? formatMoney(summary.averageOrderValue) : '—', detail: 'Revenu moyen par commande' },
    { title: 'Clients acheteurs', value: summary ? integer.format(summary.purchasingCustomers) : '—', detail: 'Clients distincts' },
    { title: 'Produits distincts', value: summary ? integer.format(summary.distinctProducts) : '—', detail: 'Références vendues' },
  ]

  const pageButton = 'rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-semibold text-slate-700 disabled:cursor-not-allowed disabled:opacity-40'

  return (
    <div className="space-y-6 bg-[#f7f8f5] p-4 md:p-6">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.18em] text-[#58764f]">Pilotage des ventes</p>
          <h2 className="mt-1 text-2xl font-bold text-slate-950">Product Sales Analytics</h2>
          <p className="mt-1 text-sm text-slate-500">Données de commandes réelles, calculées aux prix enregistrés lors de l’achat.</p>
        </div>
        {loading && <span role="status" className="text-sm font-medium text-slate-500">Actualisation…</span>}
      </header>

      <section aria-label="Filtres globaux" className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm lg:grid-cols-[1.1fr_1fr_1fr_1fr]">
        <label className="text-xs font-bold uppercase tracking-wide text-slate-500">
          Période
          <select value={preset} onChange={event => choosePreset(event.target.value as SalesPeriodPreset)} className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal normal-case text-slate-800">
            <option value="TODAY">Aujourd’hui</option>
            <option value="LAST_7_DAYS">7 derniers jours</option>
            <option value="LAST_30_DAYS">30 derniers jours</option>
            <option value="LAST_90_DAYS">90 derniers jours</option>
            <option value="THIS_YEAR">Cette année</option>
            <option value="CUSTOM">Personnalisée</option>
          </select>
        </label>
        <label className="text-xs font-bold uppercase tracking-wide text-slate-500">
          Catégorie
          <select value={categoryId} onChange={event => { setCategoryId(event.target.value); setBestSellersPage(0); setHistoryPage(0) }} className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal normal-case text-slate-800">
            <option value="">Toutes les catégories</option>
            {data?.categories.map(option => <option key={option.id} value={option.id}>{option.name}</option>)}
          </select>
        </label>
        <label className="text-xs font-bold uppercase tracking-wide text-slate-500">
          Vendeur
          <select value={sellerId} onChange={event => { setSellerId(event.target.value); setBestSellersPage(0); setHistoryPage(0) }} className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal normal-case text-slate-800">
            <option value="">Tous les vendeurs</option>
            {data?.sellers.map(option => <option key={option.id} value={option.id}>{option.name}</option>)}
          </select>
        </label>
        <div className="grid grid-cols-2 gap-2">
          <label className="text-xs font-bold uppercase tracking-wide text-slate-500">
            Du
            <input type="date" value={fromDate} onChange={event => { setPreset('CUSTOM'); setFromDate(event.target.value); setBestSellersPage(0); setHistoryPage(0) }} className="mt-1 block w-full rounded-lg border border-slate-300 px-2 py-2 text-sm font-normal normal-case text-slate-800" />
          </label>
          <label className="text-xs font-bold uppercase tracking-wide text-slate-500">
            Au
            <input type="date" value={toDate} onChange={event => { setPreset('CUSTOM'); setToDate(event.target.value); setBestSellersPage(0); setHistoryPage(0) }} className="mt-1 block w-full rounded-lg border border-slate-300 px-2 py-2 text-sm font-normal normal-case text-slate-800" />
          </label>
        </div>
      </section>

      {error && <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
        <span>{error}</span>
        <button type="button" onClick={() => setReloadCount(count => count + 1)} className="font-bold underline">Réessayer</button>
      </div>}

      <section aria-label="Indicateurs clés" className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {kpis.map((kpi, index) => (
          <article key={kpi.title} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex items-start justify-between gap-2">
              <div>
                <p className="text-sm font-medium text-slate-500">{kpi.title}</p>
                {loading && !data ? <div className="mt-3 h-8 w-32 animate-pulse rounded bg-slate-100" /> : <p className="mt-3 text-2xl font-bold tracking-tight text-slate-950">{kpi.value}</p>}
                <p className="mt-2 text-xs text-slate-500">{kpi.detail}</p>
              </div>
              <span className={`flex h-10 w-10 items-center justify-center rounded-xl ${index % 2 ? 'bg-amber-50 text-amber-700' : 'bg-[#edf1e8] text-[#58764f]'}`} aria-hidden="true">
                {['↗', '€', '▤', '◉', '◎', '▦'][index]}
              </span>
            </div>
          </article>
        ))}
      </section>

      {data && (
        <>
          <section className="grid gap-4 xl:grid-cols-[1.6fr_1fr]">
            <article className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="mb-4 flex flex-wrap items-end justify-between gap-2">
                <div>
                  <h3 className="text-base font-bold text-slate-800">Évolution des ventes</h3>
                  <p className="mt-1 text-xs text-slate-500">Revenu historique et unités vendues par {data.trendGranularity === 'DAY' ? 'jour' : 'mois'}.</p>
                </div>
                {loading && <span className="text-xs text-slate-500">Mise à jour des graphiques…</span>}
              </div>
              {data.salesTrend.length === 0 ? <p className="py-16 text-center text-sm text-slate-500">Aucune vente réussie sur cette période.</p> : (
                <div className="h-80">
                  <ResponsiveContainer width="100%" height="100%">
                    <ComposedChart data={data.salesTrend} margin={{ top: 8, right: 12, left: 0, bottom: 4 }}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="date" tick={{ fontSize: 10 }} minTickGap={24} />
                      <YAxis yAxisId="revenue" tick={{ fontSize: 10 }} />
                      <YAxis yAxisId="quantity" orientation="right" tick={{ fontSize: 10 }} />
                      <Tooltip formatter={(value: number, name: string) => [name === 'Revenu' ? formatMoney(value) : integer.format(value), name]} />
                      <Legend />
                      <Bar yAxisId="quantity" dataKey="quantitySold" name="Unités vendues" fill="#d9e3d2" radius={[4, 4, 0, 0]} />
                      <Line yAxisId="revenue" type="monotone" dataKey="revenue" name="Revenu" stroke="#58764f" strokeWidth={3} dot={false} />
                    </ComposedChart>
                  </ResponsiveContainer>
                </div>
              )}
            </article>
            <article className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h3 className="mb-2 text-base font-bold text-slate-800">Répartition des statuts</h3>
              {data.orderStatusDistribution.length === 0 ? <p className="py-16 text-center text-sm text-slate-500">Aucune commande sur cette période.</p> : (
                <div className="h-80">
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie data={data.orderStatusDistribution} dataKey="orderCount" nameKey="status" cx="50%" cy="48%" outerRadius={104} label={({ name, value }) => `${name}: ${value}`}>
                        {data.orderStatusDistribution.map((status, index) => <Cell key={status.status} fill={chartColors[index % chartColors.length]} />)}
                      </Pie>
                      <Tooltip formatter={(value: number) => [integer.format(value), 'Commandes']} />
                    </PieChart>
                  </ResponsiveContainer>
                </div>
              )}
            </article>
          </section>

          <section className="grid gap-4 xl:grid-cols-2">
            <MetricChart title="Top 10 — unités vendues" data={data.topProductsByQuantity.map(item => ({ name: item.productName, value: item.quantitySold }))} dataKey="value" color="#78916e" valueLabel="unités" />
            <MetricChart title="Top 10 — chiffre d’affaires" data={data.topProductsByRevenue.map(item => ({ name: item.productName, value: item.revenue }))} dataKey="value" color="#58764f" valueLabel="€" />
            <MetricChart title="Ventes par catégorie" data={data.salesByCategory.map(item => ({ name: item.categoryName, value: item.revenue }))} dataKey="value" color="#c19a5b" valueLabel="€" />
            <MetricChart title="Performance par vendeur" data={data.salesBySeller.slice(0, 10).map(item => ({ name: item.sellerName, value: item.revenue }))} dataKey="value" color="#65748b" valueLabel="€" />
          </section>

          <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div className="flex flex-wrap items-end justify-between gap-3 border-b border-slate-200 p-5">
              <div>
                <h3 className="text-lg font-bold text-slate-900">Meilleures ventes</h3>
                <p className="mt-1 text-sm text-slate-500">{integer.format(data.bestSellers.totalItems)} produits avec ventes sur la période</p>
              </div>
              <form onSubmit={submitSearch} className="flex flex-wrap items-end gap-2">
                <label className="text-xs font-bold text-slate-500">
                  Rechercher un produit
                  <input value={searchInput} onChange={event => setSearchInput(event.target.value)} placeholder="Nom du produit" className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-800" />
                </label>
                <label className="text-xs font-bold text-slate-500">
                  Trier par
                  <select value={sortBy} onChange={event => { setSortBy(event.target.value as 'revenue' | 'quantity'); setBestSellersPage(0) }} className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-800">
                    <option value="revenue">Chiffre d’affaires</option>
                    <option value="quantity">Quantité vendue</option>
                  </select>
                </label>
                <button type="submit" className="rounded-lg bg-slate-950 px-4 py-2 text-sm font-semibold text-white">Rechercher</button>
              </form>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[920px] text-left text-sm">
                <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <tr><th className="px-5 py-3">Produit</th><th className="px-5 py-3">Catégorie</th><th className="px-5 py-3">Vendeur</th><th className="px-5 py-3 text-right">Quantité</th><th className="px-5 py-3 text-right">Revenu</th><th className="px-5 py-3 text-right">Commandes</th><th className="px-5 py-3 text-right">% ventes</th></tr>
                </thead>
                <tbody>
                  {data.bestSellers.items.map(product => (
                    <tr key={product.productId} className="border-t border-slate-100">
                      <td className="px-5 py-3"><div className="flex items-center gap-3"><ProductThumbnail src={product.imageUrl} name={product.productName} /><span className="max-w-56 truncate font-semibold text-slate-800">{product.productName}</span></div></td>
                      <td className="px-5 py-3 text-slate-600">{product.categoryName}</td>
                      <td className="px-5 py-3 text-slate-600">{product.sellerName}</td>
                      <td className="px-5 py-3 text-right font-semibold">{integer.format(product.quantitySold)}</td>
                      <td className="px-5 py-3 text-right font-semibold">{formatMoney(product.revenue)}</td>
                      <td className="px-5 py-3 text-right">{integer.format(product.orderCount)}</td>
                      <td className="px-5 py-3 text-right">{product.salesShare.toFixed(2)}%</td>
                    </tr>
                  ))}
                  {data.bestSellers.items.length === 0 && <tr><td colSpan={7} className="px-5 py-10 text-center text-slate-500">Aucun produit vendu selon ces filtres.</td></tr>}
                </tbody>
              </table>
            </div>
            <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 text-sm text-slate-500">
              <span>Page {data.bestSellers.totalPages === 0 ? 0 : data.bestSellers.page + 1} / {data.bestSellers.totalPages}</span>
              <div className="flex gap-2">
                <button type="button" className={pageButton} disabled={data.bestSellers.page <= 0} onClick={() => setBestSellersPage(page => Math.max(0, page - 1))}>Précédent</button>
                <button type="button" className={pageButton} disabled={data.bestSellers.page + 1 >= data.bestSellers.totalPages} onClick={() => setBestSellersPage(page => page + 1)}>Suivant</button>
              </div>
            </div>
          </section>

          <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div className="flex flex-wrap items-end justify-between gap-3 border-b border-slate-200 p-5">
              <div>
                <h3 className="text-lg font-bold text-slate-900">Historique des achats</h3>
                <p className="mt-1 text-sm text-slate-500">{integer.format(data.purchaseHistory.totalItems)} lignes de produits, prix historiques inclus</p>
              </div>
              <div className="flex flex-wrap gap-2">
                <label className="text-xs font-bold text-slate-500">
                  Statut commande
                  <select value={orderStatus} onChange={event => { setOrderStatus(event.target.value); setHistoryPage(0) }} className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-800">
                    <option value="">Tous</option>
                    {['PENDING', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'REFUNDED'].map(status => <option key={status} value={status}>{status}</option>)}
                  </select>
                </label>
                <label className="text-xs font-bold text-slate-500">
                  Paiement
                  <select value={paymentStatus} onChange={event => { setPaymentStatus(event.target.value); setHistoryPage(0) }} className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-800">
                    <option value="">Tous</option>
                    {['PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED'].map(status => <option key={status} value={status}>{status}</option>)}
                  </select>
                </label>
              </div>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[1240px] text-left text-sm">
                <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <tr><th className="px-5 py-3">Commande</th><th className="px-5 py-3">Produit</th><th className="px-5 py-3">Client</th><th className="px-5 py-3">Vendeur</th><th className="px-5 py-3 text-right">Qté</th><th className="px-5 py-3 text-right">Prix unitaire</th><th className="px-5 py-3 text-right">Total ligne</th><th className="px-5 py-3">Date</th><th className="px-5 py-3">Paiement</th><th className="px-5 py-3">Commande</th></tr>
                </thead>
                <tbody>
                  {data.purchaseHistory.items.map(row => (
                    <tr key={row.orderItemId} className="border-t border-slate-100">
                      <td className="px-5 py-3 font-semibold">#{row.orderId}</td>
                      <td className="px-5 py-3"><div className="flex items-center gap-2"><ProductThumbnail src={row.imageUrl} name={row.productName} /><div><p className="max-w-44 truncate font-semibold">{row.productName}</p><p className="text-xs text-slate-500">{row.categoryName}</p></div></div></td>
                      <td className="px-5 py-3"><p className="font-medium">{row.customerName}</p><p className="text-xs text-slate-500">{row.customerEmail}</p></td>
                      <td className="px-5 py-3">{row.sellerName}</td>
                      <td className="px-5 py-3 text-right">{row.quantity}</td>
                      <td className="px-5 py-3 text-right">{formatMoney(row.unitPrice, row.currency)}</td>
                      <td className="px-5 py-3 text-right font-semibold">{formatMoney(row.totalAmount, row.currency)}</td>
                      <td className="px-5 py-3 text-xs text-slate-600">{formatPurchaseDate(row.purchasedAt)}</td>
                      <td className="px-5 py-3">{row.paymentStatus ?? '—'}</td>
                      <td className="px-5 py-3"><span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold">{row.orderStatus}</span></td>
                    </tr>
                  ))}
                  {data.purchaseHistory.items.length === 0 && <tr><td colSpan={10} className="px-5 py-10 text-center text-slate-500">Aucun achat ne correspond à ces filtres.</td></tr>}
                </tbody>
              </table>
            </div>
            <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 text-sm text-slate-500">
              <span>Page {data.purchaseHistory.totalPages === 0 ? 0 : data.purchaseHistory.page + 1} / {data.purchaseHistory.totalPages}</span>
              <div className="flex gap-2">
                <button type="button" className={pageButton} disabled={data.purchaseHistory.page <= 0} onClick={() => setHistoryPage(page => Math.max(0, page - 1))}>Précédent</button>
                <button type="button" className={pageButton} disabled={data.purchaseHistory.page + 1 >= data.purchaseHistory.totalPages} onClick={() => setHistoryPage(page => page + 1)}>Suivant</button>
              </div>
            </div>
          </section>
        </>
      )}
    </div>
  )
}
