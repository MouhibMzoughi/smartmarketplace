import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'

type Product = {
  id: number
  name: string
  description: string
  price: number
  currency: string
  imageUrl?: string
  category: string
  shopName: string
  quantity: number
}

export default function Home() {
  const [status, setStatus] = useState<'checking' | 'up' | 'down'>('checking')
  const [products, setProducts] = useState<Product[]>([])
  const [token] = useState(() => sessionStorage.getItem('token'))

  useEffect(() => {
    Promise.all([
      api.get('/health').then(() => setStatus('up')).catch(() => setStatus('down')),
      api.get('/products').then((response) => setProducts(response.data.slice(0, 4))).catch(() => setProducts([])),
    ])
  }, [])

  const categories = [
    {
      name: 'Electronique',
      description: 'Le meilleur du numérique',
      image: 'https://images.unsplash.com/photo-1498049794561-7780e7231661?w=900',
    },
    {
      name: 'Mode',
      description: 'Styles pour tous les jours',
      image: 'https://images.unsplash.com/photo-1445205170230-053b83016050?w=900',
    },
    {
      name: 'Maison',
      description: 'L’élégance à la maison',
      image: 'https://images.unsplash.com/photo-1484101403633-562f891dc89a?w=900',
    },
  ]

  return (
    <div className="min-h-screen bg-[#f7f8f5] text-slate-950">
      <header className="border-b border-slate-200/80 bg-white/90 backdrop-blur">
        <nav className="mx-auto flex h-20 max-w-7xl items-center justify-between px-6 lg:px-8">
          <Link to="/" className="flex items-center gap-3" aria-label="Smart Marketplace, accueil">
            <span className="grid h-10 w-10 place-items-center rounded-xl bg-slate-950 text-white">
              <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
                <path d="M4 9.5 12 4l8 5.5v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-8Z" />
                <path d="M9 19.5v-6h6v6M8 9.5h8" />
              </svg>
            </span>
            <span className="text-lg font-bold tracking-tight">Smart Market</span>
          </Link>

          <div className="hidden items-center gap-8 text-sm font-medium text-slate-600 md:flex">
            <Link className="transition hover:text-slate-950" to="/catalog">Catalogue</Link>
            <Link className="transition hover:text-slate-950" to="/catalog">Boutiques</Link>
            <Link className="transition hover:text-slate-950" to="/catalog">Nouveautés</Link>
          </div>

          <div className="flex items-center gap-2">
            <Link to="/cart" className="grid h-10 w-10 place-items-center rounded-full text-slate-700 transition hover:bg-slate-100" aria-label="Panier">
              <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
                <path d="M3 4h2l2.4 10.2a2 2 0 0 0 2 1.6h7.8a2 2 0 0 0 1.9-1.4L21 8H7" />
                <circle cx="10" cy="19" r="1" /><circle cx="18" cy="19" r="1" />
              </svg>
            </Link>
            {token ? (
              sessionStorage.getItem('role') === 'ADMIN' ? (
                <Link to="/admin" className="rounded-full bg-slate-950 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800">
                  Administration
                </Link>
              ) : sessionStorage.getItem('role') === 'SELLER' ? (
                <Link to="/seller" className="rounded-full bg-slate-950 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800">
                  Espace vendeur
                </Link>
              ) : (
                <Link to="/catalog" className="rounded-full bg-slate-950 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800">
                  Mon espace
                </Link>
              )
            ) : (
              <Link to="/login" className="rounded-full bg-slate-950 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800">
                Se connecter
              </Link>
            )}
          </div>
        </nav>
      </header>

      <main>
        <section className="mx-auto grid max-w-7xl items-center gap-10 px-6 py-12 lg:grid-cols-[1.05fr_.95fr] lg:px-8 lg:py-16">
          <div className="max-w-xl">
            <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-800">
              <span className={`h-2 w-2 rounded-full ${status === 'up' ? 'bg-emerald-500' : status === 'down' ? 'bg-red-500' : 'animate-pulse bg-amber-400'}`} />
              {status === 'up' ? 'Boutiques disponibles' : status === 'down' ? 'Service indisponible' : 'Connexion au marché…'}
            </div>
            <h1 className="text-5xl font-bold leading-[1.02] tracking-tight sm:text-6xl lg:text-[72px]">
              Trouvez l’essentiel,
              <span className="block text-[#5b7553]">pas le superflu.</span>
            </h1>
            <p className="mt-7 max-w-lg text-lg leading-8 text-slate-600">
              Une sélection de produits utiles, beaux et disponibles auprès de vendeurs de confiance.
            </p>
            <div className="mt-9 flex flex-col gap-3 sm:flex-row">
              <Link to="/catalog" className="inline-flex items-center justify-center gap-2 rounded-full bg-[#111811] px-7 py-4 text-sm font-bold text-white shadow-lg shadow-slate-900/10 transition hover:-translate-y-0.5 hover:bg-slate-800">
                Explorer le catalogue
                <svg viewBox="0 0 24 24" className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
                  <path d="M5 12h14M13 6l6 6-6 6" />
                </svg>
              </Link>
              {!token && (
                <Link to="/register" className="inline-flex items-center justify-center rounded-full border border-slate-300 bg-white px-7 py-4 text-sm font-bold text-slate-800 transition hover:border-slate-400">
                  Devenir vendeur
                </Link>
              )}
            </div>
          </div>

          <div className="relative mx-auto w-full max-w-xl">
            <div className="absolute -left-5 top-16 z-10 hidden rounded-2xl bg-white p-4 shadow-xl sm:block">
              <p className="text-xs font-semibold uppercase tracking-[0.18em] text-slate-400">Sélection</p>
              <p className="mt-1 text-lg font-bold">Produits vérifiés</p>
            </div>
            <div className="overflow-hidden rounded-[2rem] bg-[#dfe8d8] p-3 shadow-[0_30px_80px_-35px_rgba(15,23,42,.45)]">
              <img
                src="https://images.unsplash.com/photo-1441986300917-64674bd600d8?w=1200"
                alt="Intérieur élégant d’une boutique"
                className="h-[430px] w-full rounded-[1.5rem] object-cover sm:h-[520px]"
              />
            </div>
            <div className="absolute -bottom-5 right-5 rounded-2xl bg-[#e9eddf] px-5 py-4 shadow-lg sm:right-[-18px]">
              <p className="text-2xl font-bold">100%</p>
              <p className="text-sm text-slate-600">Sécurisé</p>
            </div>
          </div>
        </section>

        <section className="mx-auto max-w-7xl px-6 py-14 lg:px-8">
          <div className="mb-7 flex items-end justify-between">
            <div>
              <p className="text-xs font-bold uppercase tracking-[0.22em] text-[#5b7553]">Explorer</p>
              <h2 className="mt-2 text-3xl font-bold tracking-tight">Achetez par univers</h2>
            </div>
            <Link to="/catalog" className="hidden text-sm font-bold underline decoration-slate-300 underline-offset-4 sm:block">
              Tout voir
            </Link>
          </div>
          <div className="grid gap-5 md:grid-cols-3">
            {categories.map((category) => (
              <Link key={category.name} to="/catalog" className="group relative h-72 overflow-hidden rounded-3xl bg-slate-200">
                <img src={category.image} alt="" className="h-full w-full object-cover transition duration-700 group-hover:scale-105" />
                <div className="absolute inset-0 bg-gradient-to-t from-slate-950/75 via-slate-950/5 to-transparent" />
                <div className="absolute bottom-0 left-0 p-6 text-white">
                  <p className="text-xs font-semibold uppercase tracking-[0.16em] text-white/75">{category.description}</p>
                  <h3 className="mt-2 text-2xl font-bold">{category.name}</h3>
                </div>
              </Link>
            ))}
          </div>
        </section>

        <section className="bg-white py-16">
          <div className="mx-auto max-w-7xl px-6 lg:px-8">
            <div className="mb-8 flex items-end justify-between">
              <div>
                <p className="text-xs font-bold uppercase tracking-[0.22em] text-[#5b7553]">Nos coups de cœur</p>
                <h2 className="mt-2 text-3xl font-bold tracking-tight">Produits populaires</h2>
              </div>
              <Link to="/catalog" className="rounded-full border border-slate-300 px-5 py-2.5 text-sm font-bold transition hover:bg-slate-950 hover:text-white">
                Voir tout
              </Link>
            </div>

            {products.length > 0 ? (
              <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
                {products.map((product) => (
                  <article key={product.id} className="group">
                    <div className="relative aspect-[4/3] overflow-hidden rounded-2xl bg-slate-100">
                      {product.imageUrl && (
                        <img src={product.imageUrl} alt={product.name} className="h-full w-full object-cover transition duration-500 group-hover:scale-105" />
                      )}
                      <span className="absolute left-3 top-3 rounded-full bg-white px-3 py-1 text-xs font-bold shadow">
                        {product.category}
                      </span>
                    </div>
                    <h3 className="mt-4 text-base font-bold">{product.name}</h3>
                    <div className="mt-2 flex items-center justify-between">
                      <p className="text-lg font-bold">{product.price} {product.currency}</p>
                      <p className="text-xs text-slate-500">{product.quantity} en stock</p>
                    </div>
                  </article>
                ))}
              </div>
            ) : (
              <div className="rounded-3xl border border-dashed border-slate-300 p-10 text-center text-slate-500">
                Chargement des produits…
              </div>
            )}
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 bg-[#f7f8f5]">
        <div className="mx-auto flex max-w-7xl flex-col gap-4 px-6 py-8 text-sm text-slate-500 sm:flex-row sm:items-center sm:justify-between lg:px-8">
          <p>© 2026 Smart Market</p>
          <div className="flex gap-6">
            <Link to="/catalog" className="hover:text-slate-950">Catalogue</Link>
            <Link to="/login" className="hover:text-slate-950">Connexion</Link>
          </div>
        </div>
      </footer>
    </div>
  )
}
