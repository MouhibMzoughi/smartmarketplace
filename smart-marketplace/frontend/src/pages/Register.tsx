import { FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api/client'

export default function Register() {
  const navigate = useNavigate()
  const [form, setForm] = useState({ email: '', password: '', firstName: '', lastName: '', role: 'CUSTOMER', shopName: '' })
  const [error, setError] = useState('')

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError('')
    try {
      const { data } = await api.post('/auth/register', form)
      sessionStorage.setItem('token', data.token)
      sessionStorage.setItem('role', data.role)
      sessionStorage.setItem('email', data.email)
      navigate(data.role === 'SELLER' ? '/seller' : '/catalog')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Inscription impossible')
    }
  }

  return (
    <main className="min-h-screen bg-slate-50 px-4 py-10">
      <form onSubmit={submit} className="mx-auto max-w-md rounded-lg bg-white p-6 shadow">
        <h1 className="mb-6 text-2xl font-bold">Créer un compte</h1>
        {error && <p className="mb-4 rounded bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <div className="grid grid-cols-2 gap-3">
          <input className="rounded border p-2" placeholder="Prénom" value={form.firstName} onChange={e => setForm({ ...form, firstName: e.target.value })} required />
          <input className="rounded border p-2" placeholder="Nom" value={form.lastName} onChange={e => setForm({ ...form, lastName: e.target.value })} required />
        </div>
        <input className="mt-3 w-full rounded border p-2" type="email" placeholder="Email" value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} required />
        <input className="mt-3 w-full rounded border p-2" type="password" placeholder="Mot de passe (8 caractères)" value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} minLength={8} required />
        <select className="mt-3 w-full rounded border p-2" value={form.role} onChange={e => setForm({ ...form, role: e.target.value })}>
          <option value="CUSTOMER">Client</option>
          <option value="SELLER">Vendeur</option>
        </select>
        {form.role === 'SELLER' && <input className="mt-3 w-full rounded border p-2" placeholder="Nom de la boutique" value={form.shopName} onChange={e => setForm({ ...form, shopName: e.target.value })} required />}
        <button className="mt-5 w-full rounded bg-slate-900 py-2 text-white" type="submit">S'inscrire</button>
        <p className="mt-4 text-center text-sm">Déjà inscrit ? <Link className="text-blue-700" to="/login">Se connecter</Link></p>
      </form>
    </main>
  )
}
