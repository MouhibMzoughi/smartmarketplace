import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'

type CheckoutResponse = {
  orderId: number
  orderStatus: 'PENDING' | 'PAID' | 'CANCELLED' | 'REFUNDED'
  total: number
  currency: string
  paymentReference: string
  paymentStatus: 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'REFUNDED'
}

export default function Checkout() {
  const [checkout, setCheckout] = useState<CheckoutResponse | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [paid, setPaid] = useState(false)

  useEffect(() => {
    if (!sessionStorage.getItem('token')) {
      setError('Veuillez vous connecter pour payer.')
      return
    }
    startCheckout()
  }, [])

  async function startCheckout() {
    setLoading(true)
    setError('')
    try {
      const { data } = await api.post('/checkout')
      setCheckout(data)
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de créer la commande')
    } finally {
      setLoading(false)
    }
  }

  async function simulatePayment() {
    if (!checkout) return
    setLoading(true)
    setError('')
    try {
      const { data } = await api.post(`/payments/demo/${checkout.paymentReference}/succeed`)
      if (data.orderStatus === 'PAID') {
        setPaid(true)
      } else {
        setError('Le paiement a échoué. Votre panier est conservé.')
      }
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Impossible de confirmer le paiement')
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="min-h-screen bg-[#f7f8f5] px-6 py-10">
      <div className="mx-auto max-w-xl">
        <Link className="text-sm font-semibold text-slate-600" to="/cart">← Retour au panier</Link>

        <section className="mt-6 rounded-[2rem] bg-white p-7 shadow-[0_20px_60px_-35px_rgba(15,23,42,.35)] sm:p-9">
          {paid ? (
            <div className="text-center">
              <div className="mx-auto grid h-16 w-16 place-items-center rounded-full bg-emerald-100 text-emerald-700">
                <svg viewBox="0 0 24 24" className="h-8 w-8" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
                  <path d="m5 12 4 4L19 6" />
                </svg>
              </div>
              <p className="mt-5 text-xs font-bold uppercase tracking-[0.22em] text-emerald-700">Paiement confirmé</p>
              <h1 className="mt-2 text-3xl font-bold">Commande #{checkout?.orderId}</h1>
              <p className="mt-3 text-slate-600">Votre paiement a été validé et le stock a été mis à jour.</p>
              <div className="mt-7 flex flex-col gap-3 sm:flex-row sm:justify-center">
                <Link to="/catalog" className="rounded-full bg-slate-950 px-6 py-3 text-sm font-bold text-white">Continuer mes achats</Link>
                <Link to="/" className="rounded-full border border-slate-300 px-6 py-3 text-sm font-bold">Retour à l’accueil</Link>
              </div>
            </div>
          ) : (
            <>
              <p className="text-xs font-bold uppercase tracking-[0.22em] text-[#5b7553]">Finaliser la commande</p>
              <h1 className="mt-2 text-3xl font-bold">Paiement sécurisé</h1>
              <p className="mt-3 text-sm text-slate-600">
                Mode de démonstration : aucune donnée bancaire n’est demandée. Le paiement est confirmé via une simulation de webhook.
              </p>

              {error && <p className="mt-5 rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}

              {checkout ? (
                <div className="mt-7">
                  <div className="rounded-2xl border border-slate-200 bg-slate-50 p-5">
                    <div className="flex justify-between text-sm">
                      <span className="text-slate-500">Commande</span>
                      <strong>#{checkout.orderId}</strong>
                    </div>
                    <div className="mt-3 flex justify-between text-sm">
                      <span className="text-slate-500">État du paiement</span>
                      <strong>{checkout.paymentStatus === 'PENDING' ? 'En attente' : checkout.paymentStatus}</strong>
                    </div>
                    <div className="mt-5 flex items-end justify-between border-t border-slate-200 pt-5">
                      <span className="font-semibold">Total à payer</span>
                      <strong className="text-2xl">{checkout.total} {checkout.currency}</strong>
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={simulatePayment}
                    disabled={loading}
                    className="mt-5 w-full rounded-full bg-slate-950 py-4 text-sm font-bold text-white disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {loading ? 'Validation…' : 'Payer en mode démonstration'}
                  </button>
                </div>
              ) : loading ? (
                <div className="mt-7 h-40 animate-pulse rounded-2xl bg-slate-100" />
              ) : null}
            </>
          )}
        </section>
      </div>
    </main>
  )
}
