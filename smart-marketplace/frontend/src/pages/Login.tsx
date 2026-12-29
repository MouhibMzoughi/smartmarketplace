import { FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api/client'

export default function Login() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError('')
    try {
      const { data } = await api.post('/auth/login', { email, password })
      sessionStorage.setItem('token', data.token)
      sessionStorage.setItem('role', data.role)
      sessionStorage.setItem('email', data.email)
      navigate(data.role === 'ADMIN' ? '/admin' : data.role === 'SELLER' ? '/seller' : '/catalog')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Connexion impossible')
    }
  }

  return (
    <main className="min-h-screen bg-slate-50 px-4 py-12">
      <form onSubmit={submit} className="mx-auto max-w-md rounded-lg bg-white p-6 shadow">
        <h1 className="mb-6 text-2xl font-bold">Connexion</h1>
        {error && <p className="mb-4 rounded bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <label className="mb-4 block text-sm">Email
          <input className="mt-1 w-full rounded border p-2" type="email" value={email} onChange={e => setEmail(e.target.value)} required />
        </label>
        <label className="mb-6 block text-sm">Mot de passe
          <input className="mt-1 w-full rounded border p-2" type="password" value={password} onChange={e => setPassword(e.target.value)} required />
        </label>
        <button className="w-full rounded bg-slate-900 py-2 text-white" type="submit">Se connecter</button>
        <p className="mt-4 text-center text-sm">Pas de compte ? <Link className="text-blue-700" to="/register">Créer un compte</Link></p>
      </form>
    </main>
  )
}
