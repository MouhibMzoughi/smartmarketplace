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

export default function Catalog() {
  const [products, setProducts] = useState<Product[]>([])
  const [error, setError] = useState('')

  useEffect(() => {
    api.get('/products')
      .then(response => setProducts(response.data))
      .catch(() => setError('Catalogue indisponible'))
  }, [])

  async function addToCart(productId: number) {
    try {
      await api.post('/cart/items', { productId, quantity: 1 })
      setError('')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible d’ajouter au panier')
    }
  }

  return (
    <main className="min-h-screen bg-slate-50 px-6 py-10">
      <div className="mx-auto max-w-6xl">
        <div className="mb-8 flex items-center justify-between">
          <h1 className="text-3xl font-bold">Catalogue</h1>
          <div className="flex gap-3">
            <Link className="rounded border border-slate-300 px-4 py-2" to="/cart">Panier</Link>
            <Link className="rounded bg-slate-900 px-4 py-2 text-white" to="/">Accueil</Link>
          </div>
        </div>
        {error && <p className="rounded bg-red-50 p-3 text-red-700">{error}</p>}
        {products.length === 0 && !error && <p className="text-slate-600">Aucun produit pour le moment.</p>}
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {products.map(product => (
            <article key={product.id} className="rounded-lg bg-white p-5 shadow">
              {product.imageUrl && <img className="mb-4 h-40 w-full rounded object-cover" src={product.imageUrl} alt={product.name} />}
              <p className="text-xs uppercase text-slate-500">{product.category}</p>
              <h2 className="mt-1 text-lg font-semibold">{product.name}</h2>
              <p className="mt-2 line-clamp-2 text-sm text-slate-600">{product.description}</p>
              <div className="mt-4 flex items-center justify-between">
                <strong>{product.price} {product.currency}</strong>
                <span className="text-sm text-slate-500">{product.quantity} en stock</span>
              </div>
              <p className="mt-2 text-sm text-slate-500">Vendu par {product.shopName}</p>
              {sessionStorage.getItem('token') && (
                <button
                  type="button"
                  className="mt-4 w-full rounded bg-slate-900 py-2 text-white disabled:cursor-not-allowed disabled:opacity-50"
                  disabled={product.quantity < 1}
                  onClick={() => addToCart(product.id)}
                >
                  Ajouter au panier
                </button>
              )}
            </article>
          ))}
        </div>
      </div>
    </main>
  )
}
