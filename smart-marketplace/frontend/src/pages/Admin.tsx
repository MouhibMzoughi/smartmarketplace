import { FormEvent, lazy, Suspense, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api/client'

const ProductSalesAnalytics = lazy(() => import('../components/admin/ProductSalesAnalytics'))

type SalesPoint = {
  date: string
  revenue: number
  orders: number
}

type RecentOrder = {
  id: number
  customerEmail: string
  status: string
  total: number
  currency: string
  createdAt: string
  itemCount: number
}

type RecentProduct = {
  id: number
  name: string
  category: string
  shopName: string
  price: number
  currency: string
  quantity: number
  active: boolean
  createdAt: string
}

type AdminProduct = {
  id: number
  sellerId: number
  name: string
  category: string
  shopName: string
  sellerStatus: string
  price: number
  currency: string
  quantity: number
  active: boolean
  createdAt: string
}

type AdminSeller = {
  id: number
  email: string
  firstName: string
  lastName: string
  shopName: string
  status: string
  createdAt: string
}

type Dashboard = {
  paidOrders: number
  pendingOrders: number
  activeProducts: number
  activeSellers: number
  revenue: number
  sales: SalesPoint[]
  recentOrders: RecentOrder[]
  recentProducts: RecentProduct[]
}

type AdminUser = {
  id: number
  email: string
  firstName: string
  lastName: string
  role: 'ADMIN' | 'SELLER' | 'CUSTOMER'
  enabled: boolean
  mainAdmin: boolean
  sellerStatus: string | null
  createdAt: string
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat('fr-FR', {
    day: '2-digit',
    month: 'short',
  }).format(new Date(value))
}

export default function Admin() {
  const navigate = useNavigate()
  const [dashboard, setDashboard] = useState<Dashboard | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [activeTab, setActiveTab] = useState<'sales' | 'products' | 'sellers' | 'users' | 'analytics'>('sales')
  const [products, setProducts] = useState<AdminProduct[]>([])
  const [sellers, setSellers] = useState<AdminSeller[]>([])
  const [users, setUsers] = useState<AdminUser[]>([])
  const [userSearch, setUserSearch] = useState('')
  const [userRoleFilter, setUserRoleFilter] = useState('')
  const [usersLoading, setUsersLoading] = useState(false)
  const [userLoadError, setUserLoadError] = useState('')
  const [showCreateUser, setShowCreateUser] = useState(false)
  const [createForm, setCreateForm] = useState({
    email: '',
    password: '',
    firstName: '',
    lastName: '',
    role: 'CUSTOMER',
    shopName: '',
  })
  const [updating, setUpdating] = useState<string | null>(null)

  useEffect(() => {
    if (sessionStorage.getItem('role') !== 'ADMIN') {
      navigate('/login')
      return
    }
    api.get('/admin/dashboard')
      .then(response => setDashboard(response.data))
      .catch(error => setError(error.response?.data?.message ?? 'Impossible de charger les données'))
      .finally(() => setLoading(false))
  }, [navigate])

  function logout() {
    sessionStorage.clear()
    navigate('/login')
  }

  async function selectTab(tab: 'sales' | 'products' | 'sellers' | 'users' | 'analytics') {
    setActiveTab(tab)
    setError('')
    try {
      if (tab === 'products') {
        const response = await api.get('/admin/products')
        setProducts(response.data)
      } else if (tab === 'sellers') {
        const response = await api.get('/admin/sellers')
        setSellers(response.data)
      } else if (tab === 'users') {
        await loadUsers()
      }
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de charger ces données')
    }
  }

  async function loadUsers() {
    const params = new URLSearchParams()
    if (userSearch.trim()) params.set('search', userSearch.trim())
    if (userRoleFilter) params.set('role', userRoleFilter)
    setUsersLoading(true)
    setUserLoadError('')
    try {
      const query = params.toString()
      const response = await api.get(`/admin/users${query ? `?${query}` : ''}`)
      if (!Array.isArray(response.data)) {
        throw new Error('L’API a renvoyé un format de liste utilisateur inattendu')
      }
      setUsers(response.data)
    } catch (requestError: any) {
      setUsers([])
      const status = requestError.response?.status
      const serverMessage = requestError.response?.data?.message
      setUserLoadError(
        serverMessage
          ?? (status ? `Impossible de charger les utilisateurs (HTTP ${status})` : requestError.message)
          ?? 'Impossible de charger les utilisateurs'
      )
    } finally {
      setUsersLoading(false)
    }
  }

  function submitUserSearch(event: FormEvent) {
    event.preventDefault()
    void loadUsers()
  }

  async function createUser(event: FormEvent) {
    event.preventDefault()
    setUpdating('create-user')
    setError('')
    try {
      await api.post('/admin/users', createForm)
      setShowCreateUser(false)
      setCreateForm({ email: '', password: '', firstName: '', lastName: '', role: 'CUSTOMER', shopName: '' })
      await loadUsers()
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de créer l’utilisateur')
    } finally {
      setUpdating(null)
    }
  }

  async function changeUserRole(user: AdminUser, role: AdminUser['role']) {
    setUpdating(`role-${user.id}`)
    setError('')
    try {
      const response = await api.patch(`/admin/users/${user.id}/role`, { role })
      setUsers(current => current.map(item => item.id === user.id ? response.data : item))
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de modifier le rôle')
    } finally {
      setUpdating(null)
    }
  }

  async function changeUserStatus(user: AdminUser) {
    setUpdating(`status-${user.id}`)
    setError('')
    try {
      const response = await api.patch(`/admin/users/${user.id}/status`, { enabled: !user.enabled })
      setUsers(current => current.map(item => item.id === user.id ? response.data : item))
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de modifier le statut')
    } finally {
      setUpdating(null)
    }
  }

  async function updateSellerStatus(seller: AdminSeller, status: 'APPROVED' | 'SUSPENDED') {
    if (status === 'SUSPENDED' && !window.confirm(`Suspendre le compte de ${seller.shopName} ? Ses produits seront désactivés.`)) {
      return
    }
    setUpdating(`seller-${seller.id}`)
    setError('')
    try {
      const response = await api.patch(`/admin/sellers/${seller.id}/status`, { status })
      setSellers(current => current.map(item => item.id === seller.id ? response.data : item))
      if (status === 'SUSPENDED') {
        setProducts(current => current.map(product =>
          product.sellerId === seller.id ? { ...product, active: false, sellerStatus: status } : product
        ))
      }
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de modifier le compte vendeur')
    } finally {
      setUpdating(null)
    }
  }

  async function toggleProduct(product: AdminProduct) {
    setUpdating(`product-${product.id}`)
    setError('')
    try {
      const response = await api.patch(`/admin/products/${product.id}/status`, { active: !product.active })
      setProducts(current => current.map(item => item.id === product.id ? response.data : item))
    } catch (requestError: any) {
      setError(requestError.response?.data?.message ?? 'Impossible de modifier le produit')
    } finally {
      setUpdating(null)
    }
  }

  const maxRevenue = dashboard
    ? Math.max(...dashboard.sales.map(point => point.revenue), 1)
    : 1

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
              <p className="text-xs text-slate-500">Administration</p>
            </div>
          </Link>
          <div className="flex items-center gap-3">
            <Link to="/" className="hidden rounded-full border border-slate-300 px-4 py-2 text-sm font-semibold sm:block">Voir la boutique</Link>
            <button type="button" onClick={logout} className="rounded-full bg-slate-950 px-4 py-2 text-sm font-semibold text-white">Déconnexion</button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[1440px] px-6 py-8 lg:px-10">
        <div className="mb-8">
          <p className="text-xs font-bold uppercase tracking-[0.22em] text-[#5b7553]">Tableau de bord</p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight">Vue d’ensemble</h1>
        </div>

        {error && <p className="mb-6 rounded-xl bg-red-50 p-4 text-sm text-red-700">{error}</p>}
        {loading ? (
          <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
            {[1, 2, 3, 4].map(item => <div key={item} className="h-32 animate-pulse rounded-2xl bg-white" />)}
          </div>
        ) : dashboard && (
          <>
            <section className="grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Chiffre d’affaires</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.revenue.toFixed(2)} €</p>
                <p className="mt-2 text-xs font-semibold text-emerald-700">Commandes payées</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Commandes payées</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.paidOrders}</p>
                <p className="mt-2 text-xs text-amber-700">{dashboard.pendingOrders} en attente</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Produits actifs</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.activeProducts}</p>
                <p className="mt-2 text-xs text-slate-500">Visible dans le catalogue</p>
              </article>
              <article className="rounded-2xl border border-slate-200 bg-white p-5">
                <p className="text-sm text-slate-500">Vendeurs</p>
                <p className="mt-3 text-3xl font-bold">{dashboard.activeSellers}</p>
                <p className="mt-2 text-xs text-slate-500">Profils approuvés</p>
              </article>
            </section>

            <section className="mt-6 grid gap-6 xl:grid-cols-[1.55fr_1fr]">
              <article className="rounded-2xl border border-slate-200 bg-white p-6">
                <div className="mb-6 flex items-center justify-between">
                  <div>
                    <p className="text-sm text-slate-500">Derniers 7 jours</p>
                    <h2 className="mt-1 text-xl font-bold">Évolution des ventes</h2>
                  </div>
                  <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-bold text-emerald-700">Payées</span>
                </div>
                <div className="flex h-64 items-end gap-3">
                  {dashboard.sales.map(point => (
                    <div key={point.date} className="flex h-full flex-1 flex-col items-center justify-end">
                      <div className="relative w-full max-w-16 rounded-t-lg bg-[#5b7553] transition" style={{ height: `${Math.max((point.revenue / maxRevenue) * 180, 8)}px` }}>
                        {point.revenue > 0 && (
                          <span className="absolute -top-6 left-1/2 -translate-x-1/2 whitespace-nowrap text-xs font-bold">
                            {point.revenue.toFixed(0)} €
                          </span>
                        )}
                      </div>
                      <p className="mt-3 text-xs text-slate-500">{point.date}</p>
                      <p className="text-[11px] text-slate-400">{point.orders} cmd</p>
                    </div>
                  ))}
                </div>
              </article>

              <article className="rounded-2xl border border-slate-200 bg-white p-6">
                <h2 className="text-xl font-bold">Dernières commandes</h2>
                <div className="mt-5 space-y-3">
                  {dashboard.recentOrders.length === 0 ? (
                    <p className="py-10 text-center text-sm text-slate-500">Aucune commande</p>
                  ) : dashboard.recentOrders.slice(0, 5).map(order => (
                    <div key={order.id} className="flex items-center justify-between border-b border-slate-100 pb-3 last:border-0">
                      <div>
                        <p className="text-sm font-bold">Commande #{order.id}</p>
                        <p className="mt-1 max-w-[180px] truncate text-xs text-slate-500">{order.customerEmail}</p>
                      </div>
                      <div className="text-right">
                        <p className="text-sm font-bold">{order.total.toFixed(2)} {order.currency}</p>
                        <span className={`mt-1 inline-block text-xs font-semibold ${order.status === 'PAID' ? 'text-emerald-700' : order.status === 'PENDING' ? 'text-amber-700' : 'text-slate-500'}`}>
                          {order.status}
                        </span>
                      </div>
                    </div>
                  ))}
                </div>
              </article>
            </section>

            <section className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white">
              <div className="flex border-b border-slate-200 px-6">
                <button type="button" onClick={() => void selectTab('sales')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'sales' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Commandes
                </button>
                <button type="button" onClick={() => void selectTab('products')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'products' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Produits
                </button>
                <button type="button" onClick={() => void selectTab('sellers')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'sellers' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Vendeurs
                </button>
                <button type="button" onClick={() => void selectTab('users')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'users' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Utilisateurs
                </button>
                <button type="button" onClick={() => void selectTab('analytics')} className={`border-b-2 px-4 py-4 text-sm font-bold ${activeTab === 'analytics' ? 'border-slate-950 text-slate-950' : 'border-transparent text-slate-500'}`}>
                  Product Sales Analytics
                </button>
              </div>

              {activeTab === 'analytics' ? (
                <Suspense fallback={<div role="status" className="p-8 text-center text-sm text-slate-500">Chargement des analyses…</div>}>
                  <ProductSalesAnalytics />
                </Suspense>
              ) : activeTab === 'sales' ? (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-6 py-3">Commande</th>
                        <th className="px-6 py-3">Client</th>
                        <th className="px-6 py-3">Articles</th>
                        <th className="px-6 py-3">Date</th>
                        <th className="px-6 py-3">Statut</th>
                        <th className="px-6 py-3 text-right">Total</th>
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.recentOrders.map(order => (
                        <tr key={order.id} className="border-t border-slate-100">
                          <td className="px-6 py-4 font-bold">#{order.id}</td>
                          <td className="px-6 py-4 text-slate-600">{order.customerEmail}</td>
                          <td className="px-6 py-4">{order.itemCount}</td>
                          <td className="px-6 py-4 text-slate-600">{formatDate(order.createdAt)}</td>
                          <td className="px-6 py-4"><span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold">{order.status}</span></td>
                          <td className="px-6 py-4 text-right font-bold">{order.total.toFixed(2)} {order.currency}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : activeTab === 'products' ? (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-6 py-3">Produit</th>
                        <th className="px-6 py-3">Vendeur</th>
                        <th className="px-6 py-3">Catégorie</th>
                        <th className="px-6 py-3">Stock</th>
                        <th className="px-6 py-3">Visibilité</th>
                        <th className="px-6 py-3 text-right">Prix</th>
                        <th className="px-6 py-3 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {products.map(product => (
                        <tr key={product.id} className="border-t border-slate-100">
                          <td className="px-6 py-4 font-bold">{product.name}</td>
                          <td className="px-6 py-4 text-slate-600">
                            {product.shopName}
                            {product.sellerStatus === 'SUSPENDED' && <span className="ml-2 text-xs font-semibold text-red-700">Suspendu</span>}
                          </td>
                          <td className="px-6 py-4">{product.category}</td>
                          <td className="px-6 py-4">{product.quantity}</td>
                          <td className="px-6 py-4">
                            <span className={`rounded-full px-3 py-1 text-xs font-bold ${product.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-600'}`}>
                              {product.active ? 'Visible' : 'Désactivé'}
                            </span>
                          </td>
                          <td className="px-6 py-4 text-right font-bold">{product.price.toFixed(2)} {product.currency}</td>
                          <td className="px-6 py-4 text-right">
                            <button
                              type="button"
                              disabled={updating === `product-${product.id}` || (!product.active && product.sellerStatus === 'SUSPENDED')}
                              onClick={() => void toggleProduct(product)}
                              className="rounded-full border border-slate-300 px-3 py-1.5 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-50"
                            >
                              {product.active ? 'Désactiver' : 'Activer'}
                            </button>
                          </td>
                        </tr>
                      ))}
                      {products.length === 0 && <tr><td colSpan={7} className="px-6 py-8 text-center text-slate-500">Aucun produit.</td></tr>}
                    </tbody>
                  </table>
                </div>
              ) : activeTab === 'sellers' ? (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-6 py-3">Boutique</th>
                        <th className="px-6 py-3">Vendeur</th>
                        <th className="px-6 py-3">Inscription</th>
                        <th className="px-6 py-3">Statut</th>
                        <th className="px-6 py-3 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {sellers.map(seller => (
                        <tr key={seller.id} className="border-t border-slate-100">
                          <td className="px-6 py-4 font-bold">{seller.shopName}</td>
                          <td className="px-6 py-4">
                            <p>{seller.firstName} {seller.lastName}</p>
                            <p className="text-xs text-slate-500">{seller.email}</p>
                          </td>
                          <td className="px-6 py-4 text-slate-600">{formatDate(seller.createdAt)}</td>
                          <td className="px-6 py-4">
                            <span className={`rounded-full px-3 py-1 text-xs font-bold ${seller.status === 'APPROVED' ? 'bg-emerald-50 text-emerald-700' : seller.status === 'SUSPENDED' ? 'bg-red-50 text-red-700' : 'bg-amber-50 text-amber-700'}`}>
                              {seller.status === 'APPROVED' ? 'Approuvé' : seller.status === 'SUSPENDED' ? 'Suspendu' : 'En attente'}
                            </span>
                          </td>
                          <td className="space-x-2 px-6 py-4 text-right">
                            {seller.status !== 'APPROVED' && (
                              <button
                                type="button"
                                disabled={updating === `seller-${seller.id}`}
                                onClick={() => void updateSellerStatus(seller, 'APPROVED')}
                                className="rounded-full bg-slate-950 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                              >
                                {seller.status === 'SUSPENDED' ? 'Réactiver' : 'Approuver'}
                              </button>
                            )}
                            {seller.status !== 'SUSPENDED' && (
                              <button
                                type="button"
                                disabled={updating === `seller-${seller.id}`}
                                onClick={() => void updateSellerStatus(seller, 'SUSPENDED')}
                                className="rounded-full bg-red-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                              >
                                Suspendre
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                      {sellers.length === 0 && <tr><td colSpan={5} className="px-6 py-8 text-center text-slate-500">Aucun vendeur.</td></tr>}
                    </tbody>
                  </table>
                </div>
              ) : (
                <div>
                  <div className="flex flex-wrap items-end gap-3 border-b border-slate-200 p-5">
                    <form onSubmit={submitUserSearch} className="flex flex-wrap items-end gap-3">
                      <label className="text-xs font-bold uppercase text-slate-500">
                        Recherche
                        <input
                          className="mt-1 block w-64 rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal normal-case"
                          value={userSearch}
                          onChange={event => setUserSearch(event.target.value)}
                          placeholder="Nom ou email"
                        />
                      </label>
                      <label className="text-xs font-bold uppercase text-slate-500">
                        Rôle
                        <select
                          className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal normal-case"
                          value={userRoleFilter}
                          onChange={event => setUserRoleFilter(event.target.value)}
                        >
                          <option value="">Tous</option>
                          <option value="CUSTOMER">Client</option>
                          <option value="SELLER">Vendeur</option>
                          <option value="ADMIN">Administrateur</option>
                        </select>
                      </label>
                      <button type="submit" disabled={usersLoading} className="rounded-lg bg-slate-100 px-4 py-2 text-sm font-semibold disabled:opacity-50">
                        Rechercher
                      </button>
                    </form>
                    <button type="button" onClick={() => setShowCreateUser(current => !current)} className="ml-auto rounded-lg bg-slate-950 px-4 py-2 text-sm font-semibold text-white">
                      {showCreateUser ? 'Fermer' : 'Créer un utilisateur'}
                    </button>
                  </div>

                  {showCreateUser && (
                    <form onSubmit={createUser} className="grid gap-3 border-b border-slate-200 bg-slate-50 p-5 md:grid-cols-3">
                      <input className="rounded-lg border border-slate-300 px-3 py-2" type="email" placeholder="Email" value={createForm.email} onChange={event => setCreateForm({ ...createForm, email: event.target.value })} required />
                      <input className="rounded-lg border border-slate-300 px-3 py-2" type="password" minLength={8} placeholder="Mot de passe" value={createForm.password} onChange={event => setCreateForm({ ...createForm, password: event.target.value })} required />
                      <select className="rounded-lg border border-slate-300 px-3 py-2" value={createForm.role} onChange={event => setCreateForm({ ...createForm, role: event.target.value })}>
                        <option value="CUSTOMER">Client</option>
                        <option value="SELLER">Vendeur</option>
                        <option value="ADMIN">Administrateur</option>
                      </select>
                      <input className="rounded-lg border border-slate-300 px-3 py-2" placeholder="Prénom" value={createForm.firstName} onChange={event => setCreateForm({ ...createForm, firstName: event.target.value })} required />
                      <input className="rounded-lg border border-slate-300 px-3 py-2" placeholder="Nom" value={createForm.lastName} onChange={event => setCreateForm({ ...createForm, lastName: event.target.value })} required />
                      {createForm.role === 'SELLER' ? (
                        <input className="rounded-lg border border-slate-300 px-3 py-2" placeholder="Nom de la boutique" value={createForm.shopName} onChange={event => setCreateForm({ ...createForm, shopName: event.target.value })} required />
                      ) : <div />}
                      <button type="submit" disabled={updating === 'create-user'} className="rounded-lg bg-slate-950 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50 md:col-span-3">
                        Créer
                      </button>
                    </form>
                  )}

                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                        <tr>
                          <th className="px-6 py-3">Utilisateur</th>
                          <th className="px-6 py-3">Rôle</th>
                          <th className="px-6 py-3">Boutique</th>
                          <th className="px-6 py-3">Statut</th>
                          <th className="px-6 py-3 text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {usersLoading ? (
                          <tr><td colSpan={5} className="px-6 py-8 text-center text-slate-500">Chargement des utilisateurs…</td></tr>
                        ) : userLoadError ? (
                          <tr><td colSpan={5} role="alert" className="px-6 py-8 text-center text-red-700">{userLoadError}</td></tr>
                        ) : users.map(user => {
                          const protectedUser = user.mainAdmin
                            || user.email.toLowerCase() === (sessionStorage.getItem('email') ?? '').toLowerCase()
                          return (
                            <tr key={user.id} className="border-t border-slate-100">
                              <td className="px-6 py-4">
                                <p className="font-bold">{user.firstName} {user.lastName}</p>
                                <p className="text-xs text-slate-500">{user.email}{protectedUser ? ' · Admin principal' : ''}</p>
                              </td>
                              <td className="px-6 py-4">
                                <select
                                  className="rounded-lg border border-slate-300 px-2 py-1.5"
                                  value={user.role}
                                  disabled={protectedUser || updating === `role-${user.id}`}
                                  onChange={event => void changeUserRole(user, event.target.value as AdminUser['role'])}
                                >
                                  <option value="CUSTOMER">Client</option>
                                  <option value="SELLER">Vendeur</option>
                                  <option value="ADMIN">Administrateur</option>
                                </select>
                              </td>
                              <td className="px-6 py-4 text-slate-600">{user.sellerStatus ?? '—'}</td>
                              <td className="px-6 py-3">
                                <span className={`rounded-full px-3 py-1 text-xs font-bold ${user.enabled ? 'bg-emerald-50 text-emerald-700' : 'bg-red-50 text-red-700'}`}>
                                  {user.enabled ? 'Actif' : 'Désactivé'}
                                </span>
                              </td>
                              <td className="px-6 py-4 text-right">
                                <button
                                  type="button"
                                  disabled={protectedUser || updating === `status-${user.id}`}
                                  onClick={() => void changeUserStatus(user)}
                                  className="rounded-full border border-slate-300 px-3 py-1.5 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-50"
                                >
                                  {user.enabled ? 'Désactiver' : 'Activer'}
                                </button>
                              </td>
                            </tr>
                          )
                        })}
                        {!usersLoading && !userLoadError && users.length === 0 && <tr><td colSpan={5} className="px-6 py-8 text-center text-slate-500">Aucun utilisateur.</td></tr>}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </section>
          </>
        )}
      </main>
    </div>
  )
}
