import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'

type CartItem = {
  productId: number
  productName: string
  imageUrl?: string
  unitPrice: number
  currency: string
  quantity: number
  availableQuantity: number
  subtotal: number
}

type CartResponse = {
  cartId: number
  items: CartItem[]
  total: number
  currency: string
  itemCount: number
}

export default function Cart() {
  const [cart, setCart] = useState<CartResponse | null>(null)
  const [error, setError] = useState('')

  async function load() {
    try {
      const { data } = await api.get('/cart')
      setCart(data)
      setError('')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de charger le panier')
    }
  }

  useEffect(() => {
    load()
  }, [])

  async function updateQuantity(productId: number, quantity: number) {
    if (quantity < 1) return
    try {
      const { data } = await api.put(`/cart/items/${productId}`, { quantity })
      setCart(data)
      setError('')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de modifier la quantité')
    }
  }

  async function removeItem(productId: number) {
    try {
      const { data } = await api.delete(`/cart/items/${productId}`)
      setCart(data)
      setError('')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de retirer le produit')
    }
  }

  async function clearCart() {
    try {
      const { data } = await api.delete('/cart')
      setCart(data)
      setError('')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de vider le panier')
    }
  }

  return (
    <main className="min-h-screen bg-slate-50 px-6 py-10">
      <div className="mx-auto max-w-4xl">
        <div className="mb-8 flex items-center justify-between">
          <h1 className="text-3xl font-bold">Mon panier</h1>
          <Link className="rounded border border-slate-300 px-4 py-2" to="/catalog">Continuer mes achats</Link>
        </div>
        {error && <p className="mb-4 rounded bg-red-50 p-3 text-red-700">{error}</p>}
        {!cart?.items.length ? (
          <p className="rounded bg-white p-6 shadow">Votre panier est vide.</p>
        ) : (
          <>
            <div className="space-y-3">
              {cart.items.map(item => (
                <article key={item.productId} className="flex items-center gap-4 rounded-lg bg-white p-4 shadow">
                  {item.imageUrl && <img className="h-20 w-20 rounded object-cover" src={item.imageUrl} alt={item.productName} />}
                  <div className="flex-1">
                    <h2 className="font-semibold">{item.productName}</h2>
                    <p className="text-sm text-slate-500">{item.unitPrice} {item.currency}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button type="button" className="h-8 w-8 rounded border" onClick={() => updateQuantity(item.productId, item.quantity - 1)}>−</button>
                    <span className="w-8 text-center">{item.quantity}</span>
                    <button type="button" className="h-8 w-8 rounded border" disabled={item.quantity >= item.availableQuantity} onClick={() => updateQuantity(item.productId, item.quantity + 1)}>+</button>
                  </div>
                  <strong className="w-24 text-right">{item.subtotal} {item.currency}</strong>
                  <button type="button" className="text-sm text-red-700" onClick={() => removeItem(item.productId)}>Retirer</button>
                </article>
              ))}
            </div>
            <div className="mt-6 rounded-lg bg-white p-5 shadow">
              <div className="flex justify-between"><span>{cart.itemCount} article(s)</span><strong>{cart.total} {cart.currency}</strong></div>
              <div className="mt-5 flex flex-col gap-3 sm:flex-row sm:justify-between">
                <button type="button" className="rounded border border-red-300 px-3 py-2 text-sm text-red-700" onClick={clearCart}>Vider le panier</button>
                {sessionStorage.getItem('token') ? (
                  <Link to="/checkout" className="rounded bg-slate-900 px-6 py-3 text-center text-sm font-bold text-white">Passer au paiement</Link>
                ) : (
                  <Link to="/login" className="rounded bg-slate-900 px-6 py-3 text-center text-sm font-bold text-white">Se connecter pour payer</Link>
                )}
              </div>
            </div>
          </>
        )}
      </div>
    </main>
  )
}
