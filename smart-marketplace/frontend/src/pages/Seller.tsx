import { FormEvent, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api/client'

type Category = {
  id: number
  name: string
}

type SellerProduct = {
  id: number
  name: string
  category: string
  price: number
  currency: string
  quantity: number
  active: boolean
  createdAt: string
}

type Sale = {
  orderId: number
  productName: string
  quantity: number
  unitPrice: number
  subtotal: number
  currency: string
  status: string
  createdAt: string
}

type Dashboard = {
  shopName: string
  status: string
  commissionRate: number
  activeProducts: number
  inactiveProducts: number
  unitsSold: number
  grossSales: number
  commissions: number
  netSales: number
  sales: { date: string; total: number }[]
  recentSales: Sale[]
  products: SellerProduct[]
}

type ProductForm = {
  name: string
  description: string
  price: string
  currency: string
  imageUrl: string
  categoryId: string
  quantity: string
}

const emptyForm: ProductForm = {
  name: '',
  description: '',
  price: '',
  currency: 'EUR',
  imageUrl: '',
  categoryId: '',
  quantity: '0',
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(new Date(value))
}

export default function Seller() {
  const navigate = useNavigate()
  const [dashboard, setDashboard] = useState<Dashboard | null>(null)
  const [categories, setCategories] = useState<Category[]>([])
  const [form, setForm] = useState<ProductForm>(emptyForm)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [activeTab, setActiveTab] = useState<'products' | 'sales'>('products')

  async function loadDashboard() {
    const { data } = await api.get('/seller/dashboard')
    setDashboard(data)
  }

  useEffect(() => {
    if (sessionStorage.getItem('role') !== 'SELLER') {
      navigate('/login')
      return
    }
    Promise.all([loadDashboard(), api.get('/categories').then(response => setCategories(response.data))])
      .catch(e => setError(e.response?.data?.message ?? 'Impossible de charger votre espace vendeur'))
      .finally(() => setLoading(false))
  }, [navigate])

  async function createProduct(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      await api.post('/seller/products', {
        ...form,
        price: Number(form.price),
        categoryId: Number(form.categoryId),
        quantity: Number(form.quantity),
      })
      setForm(emptyForm)
      await loadDashboard()
      setNotice('Votre produit a été ajouté au catalogue.')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible d’ajouter ce produit')
    } finally {
      setSaving(false)
    }
  }

  async function deactivateProduct(product: SellerProduct) {
    setError('')
    setNotice('')
    try {
      await api.delete(`/seller/products/${product.id}`)
      await loadDashboard()
      setNotice(`« ${product.name} » a été retiré du catalogue.`)
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de retirer ce produit')
    }
  }

  function logout() {
    sessionStorage.clear()
    navigate('/login')
  }

  const maxSales = dashboard ? Math.max(...dashboard.sales.map(point => point.total), 1) : 1

  return (
    <div className="min-h-screen bg-[#f4f6f2] text-slate-950">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex h-20 max-w-[1440px] items-center justify-between px-6 lg:px-10">
          <Link to="/" className="flex items-center gap-3">
            <span className="grid h-10 w-10 place-items-center rounded-xl bg-slate-950 text-white">
              <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
                <path d="M4 9.5 12 4l8 5.5v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-8Z" />
                <path d="M9 19.5v-6h6v6M8 9.5h8" />
              </svg>
            </span>
            <div>
              <p className="font-bold">Smart Market</p>
              <p className="text-xs text-slate-500">Espace vendeur</p>
            </div>
          </Link>
          <div className="flex items-center gap-3">
            <Link to="/catalog" className="hidden rounded-full border border-slate-300 px-4 py-2 text-sm font-semibold sm:block">Voir la boutique</Link>
            <button type="button" onClick={logout} className="rounded-full bg-slate-950 px-4 py-2 text-sm font-semibold text-white">Déconnexion</button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[1440px] px-6 py-8 lg:px-10">
        <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-[#5b7553]">Votre boutique</p>
            <h1 className="mt-2 text-3xl font-bold tracking-tight">{dashboard?.shopName ?? 'Tableau de bord'}</h1>
          </div>
          {dashboard && (
            <span className={`rounded-full px-4 py-2 text-sm font-bold ${dashboard.status === 'APPROVED' ? 'bg-emerald-100 text-emerald-800' : dashboard.status === 'SUSPENDED' ? 'bg-red-100 text-red-800' : 'bg-amber-100 text-amber-800'}`}>
              {dashboard.status === 'APPROVED' ? 'Boutique approuvée' : dashboard.status === 'SUSPENDED' ? 'Boutique suspendue' : 'Compte en attente'}
            </span>
          )}
        </div>

        {dashboard?.status === 'PENDING' && (
          <p className="mb-6 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
            Votre profil vendeur est marqué en attente de validation. Pour toute question sur son statut, contactez l’administration. Vous pouvez suivre votre catalogue et vos ventes ici.
          </p>
        )}
        {error && <p className="mb-5 rounded-xl bg-red-50 p-4 text-sm text-red-700">{error}</p>}
        {notice && <p className="mb-5 rounded-xl bg-emerald-50 p-4 text-sm text-emerald-800">{notice}</p>}

        {loading ? (
          <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
            {[1, 2, 3, 4].map(item => <div key={item} className="h-32 animate-pulse rounded-2xl bg-white" />)}
          </div>
        ) : dashboard && (
          <>
            <section className="grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Ventes brutes encaissées</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.grossSales.toFixed(2)} €</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Après commission ({dashboard.commissionRate}%)</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.netSales.toFixed(2)} €</p>
                <p className="mt-2 text-xs text-slate-500">Commissions : {dashboard.commissions.toFixed(2)} €</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Articles vendus</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.unitsSold}</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Produits au catalogue</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.activeProducts}</p>
                <p className="mt-2 text-xs text-slate-500">{dashboard.inactiveProducts} retiré(s)</p>
              </article>
            </section>

            <section className="mt-6 grid gap-6 xl:grid-cols-[1fr_1.2fr]">
              <article className="rounded-2xl border border-slate-200 bg-white p-6">
                <p className="text-sm text-slate-500">Derniers 7 jours</p>
                <h2 className="mt-1 text-xl font-bold">Mes ventes</h2>
                <div className="mt-6 flex h-56 items-end gap-3">
                  {dashboard.sales.map(point => (
                    <div key={point.date} className="flex h-full flex-1 flex-col items-center justify-end">
                      <div className="relative w-full max-w-14 rounded-t-lg bg-[#5b7553]" style={{ height: `${Math.max((point.total / maxSales) * 150, 8)}px` }}>
                        {point.total > 0 && <span className="absolute -top-6 left-1/2 -translate-x-1/2 whitespace-nowrap text-xs font-bold">{point.total.toFixed(0)} €</span>}
                      </div>
                      <p className="mt-3 text-xs text-slate-500">{point.date}</p>
                    </div>
                  ))}
                </div>
              </article>

              <article className="rounded-2xl border border-slate-200 bg-white p-6">
                <h2 className="text-xl font-bold">Ajouter un produit</h2>
                <form onSubmit={createProduct} className="mt-5 grid gap-3 sm:grid-cols-2">
                  <input className="rounded-xl border border-slate-300 px-4 py-3 sm:col-span-2" placeholder="Nom du produit" maxLength={200} value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} required />
                  <textarea className="min-h-20 rounded-xl border border-slate-300 px-4 py-3 sm:col-span-2" placeholder="Description" value={form.description} onChange={e => setForm({ ...form, description: e.target.value })} />
                  <input className="rounded-xl border border-slate-300 px-4 py-3" type="number" min="0.01" step="0.01" placeholder="Prix" value={form.price} onChange={e => setForm({ ...form, price: e.target.value })} required />
                  <input className="rounded-xl border border-slate-300 px-4 py-3" type="number" min="0" step="1" placeholder="Stock initial" value={form.quantity} onChange={e => setForm({ ...form, quantity: e.target.value })} required />
                  <select className="rounded-xl border border-slate-300 px-4 py-3" value={form.categoryId} onChange={e => setForm({ ...form, categoryId: e.target.value })} required>
                    <option value="">Choisir une catégorie</option>
                    {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
                  </select>
                  <input className="rounded-xl border border-slate-300 px-4 py-3" placeholder="URL de l’image (facultatif)" value={form.imageUrl} onChange={e => setForm({ ...form, imageUrl: e.target.value })} />
                  <button disabled={saving} type="submit" className="rounded-xl bg-slate-950 px-5 py-3 text-sm font-bold text-white disabled:opacity-60 sm:col-span-2">
                    {saving ? 'Ajout en cours…' : 'Publier le produit'}
                  </button>
                </form>
              </article>
            </section>

            <section className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white">
              <div className="flex border-b border-slate-200 px-6">
                <button type="button" onClick={() => setActiveTab('products')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'products' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Mes produits ({dashboard.products.length})
                </button>
                <button type="button" onClick={() => setActiveTab('sales')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'sales' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Mes ventes ({dashboard.recentSales.length})
                </button>
              </div>

              {activeTab === 'products' ? (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-6 py-3">Produit</th>
                        <th className="px-6 py-3">Catégorie</th>
                        <th className="px-6 py-3">Stock</th>
                        <th className="px-6 py-3">Statut</th>
                        <th className="px-6 py-3 text-right">Prix</th>
                        <th className="px-6 py-3" />
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.products.map(product => (
                        <tr key={product.id} className="border-t border-slate-100">
                          <td className="px-6 py-4 font-bold">{product.name}</td>
                          <td className="px-6 py-4 text-slate-600">{product.category}</td>
                          <td className="px-6 py-4">{product.quantity}</td>
                          <td className="px-6 py-4"><span className={`rounded-full px-3 py-1 text-xs font-bold ${product.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-500'}`}>{product.active ? 'En ligne' : 'Retiré'}</span></td>
                          <td className="px-6 py-4 text-right font-bold">{product.price.toFixed(2)} {product.currency}</td>
                          <td className="px-6 py-4 text-right">
                            {product.active && <button type="button" onClick={() => deactivateProduct(product)} className="text-xs font-semibold text-red-700 hover:underline">Retirer</button>}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                  {dashboard.products.length === 0 && <p className="p-8 text-center text-sm text-slate-500">Vous n’avez pas encore ajouté de produit.</p>}
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-6 py-3">Commande</th>
                        <th className="px-6 py-3">Produit</th>
                        <th className="px-6 py-3">Quantité</th>
                        <th className="px-6 py-3">Date</th>
                        <th className="px-6 py-3">Statut</th>
                        <th className="px-6 py-3 text-right">Montant brut</th>
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.recentSales.map((sale, index) => (
                        <tr key={`${sale.orderId}-${sale.productName}-${index}`} className="border-t border-slate-100">
                          <td className="px-6 py-4 font-bold">#{sale.orderId}</td>
                          <td className="px-6 py-4">{sale.productName}</td>
                          <td className="px-6 py-4">{sale.quantity}</td>
                          <td className="px-6 py-4 text-slate-600">{formatDate(sale.createdAt)}</td>
                          <td className="px-6 py-4"><span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold">{sale.status}</span></td>
                          <td className="px-6 py-4 text-right font-bold">{sale.subtotal.toFixed(2)} {sale.currency}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                  {dashboard.recentSales.length === 0 && <p className="p-8 text-center text-sm text-slate-500">Aucune vente pour le moment.</p>}
                </div>
              )}
            </section>
          </>
        )}
      </main>
    </div>
  )
}
