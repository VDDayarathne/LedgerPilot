import { BrowserRouter, Navigate, NavLink, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth/AuthContext'
import { useEffect, useState } from 'react'
import { LayoutDashboard, BookOpen, Building2, Users, ShieldCheck, ArrowLeftRight, LogOut, ArrowUpRight, Files } from 'lucide-react'
import { api, errorMessage } from './api/client'
import { Brand } from './components/Brand'
import { ThemeToggle } from './components/ThemeToggle'
import { LedgerSetup } from './pages/LedgerSetup'
import { Journals, NewJournal, JournalDetail } from './pages/Journals'
import { Banking, BankWorkspace, BankImportReview, BankMatch, BankReconciliationDetail } from './pages/Banking'
import { Documents, DocumentReview } from './pages/Documents'
import { Expenses, NewExpense, ExpenseDetail, ExpenseSettings } from './pages/Expenses'
import { AcceptInvitation, ForgotPassword, Login, Members, OrganizationList, OrganizationSettings, Profile, Register, ResetPassword, VerifyEmail } from './pages/pages'
import './App.css'

function Protected() {
  const { user, ready, expired } = useAuth(), location = useLocation()
  if (!ready) return <div className="center-card"><span className="spinner"/> Restoring your session…</div>
  if (!user) return <Navigate to={expired ? '/session-expired' : '/login'} replace state={{ from: location.pathname }}/>
  return <Outlet/>
}
function TenantRequired() { const { user } = useAuth(); return user?.activeTenantId ? <Outlet/> : <Navigate to="/organizations" replace/> }

function Shell() {
  const { user, logout } = useAuth(), navigate = useNavigate()
  const [organization, setOrganization] = useState({ name: '', role: '' })
  useEffect(() => {
    let active = true
    api.get('/organization').then(r => { if (active) setOrganization(r.data) }).catch(() => { if (active) setOrganization({ name: '', role: '' }) })
    return () => { active = false }
  }, [user?.activeTenantId])
  const admin = organization.role === 'OWNER' || organization.role === 'ADMIN'
  const ledger = ['OWNER', 'ACCOUNTANT', 'VIEWER'].includes(organization.role)
  return <div className="app-shell"><a className="skip-link" href="#main-content">Skip to content</a><aside><Brand/><div className="sidebar-caption">WORKSPACE</div><nav aria-label="Main navigation">
    <NavLink to="/app" end><LayoutDashboard size={18}/>Overview</NavLink>
    {ledger && <><NavLink to="/app/ledger"><BookOpen size={18}/>Ledger setup</NavLink><NavLink to="/app/journals"><BookOpen size={18}/>Journals & posting</NavLink><NavLink to="/app/banking"><ArrowLeftRight size={18}/>Banking & reconciliation</NavLink></>}
    {organization.role && organization.role !== 'ADMIN' && <NavLink to="/app/documents"><Files size={18}/>Document inbox</NavLink>}
    {organization.role && organization.role !== 'ADMIN' && <NavLink to="/app/expenses"><BookOpen size={18}/>Expenses & approvals</NavLink>}
    {admin && <NavLink to="/app/organization"><Building2 size={18}/>Organization</NavLink>}
    {admin && <NavLink to="/app/members"><Users size={18}/>People & roles</NavLink>}
    <NavLink to="/app/profile"><ShieldCheck size={18}/>Profile & security</NavLink>
    <NavLink to="/organizations"><ArrowLeftRight size={18}/>Switch organization</NavLink>
  </nav><div className="sidebar-bottom"><ThemeToggle/><button className="ghost" onClick={() => logout().then(() => navigate('/login'))}><LogOut size={16}/>Sign out</button><small>Clarity for every financial decision.</small></div></aside><main id="main-content"><header><span className="workspace-title"><span className="status-dot"/>{organization.name || 'Your workspace'}</span><div><small>{organization.role || 'ACTIVE WORKSPACE'}</small><strong>{user?.displayName}</strong></div></header><Outlet key={user?.activeTenantId}/></main></div>
}

function Overview() {
  const { user } = useAuth()
  const [data, setData] = useState<{ name: string; role: string; baseCurrency: string } | null>(null)
  const [summary, setSummary] = useState<{ activeAccounts: number; openPeriods: number; activeTaxCodes: number } | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    api.get('/organization', { signal: controller.signal }).then(async r => {
      setData(r.data)
      if (['OWNER', 'ACCOUNTANT', 'VIEWER'].includes(r.data.role)) {
        const result = await api.get('/ledger/summary', { signal: controller.signal }); setSummary(result.data)
      }
    }).catch(e => { if (!controller.signal.aborted) setError(errorMessage(e)) })
    return () => controller.abort()
  }, [])
  return <section className="page"><div className="eyebrow">YOUR BUSINESS, IN FOCUS</div><h1>Welcome back, {user?.displayName.split(' ')[0]}.</h1><p className="lead">A clear starting point for {data?.name || 'your organization'}.</p>
    {error && <div className="notice" role="alert">{error}</div>}
    {summary && <div className="metric-grid"><article><BookOpen size={20}/><span>Active accounts</span><strong>{summary.activeAccounts}</strong><small>Your organization’s chart</small></article><article><Building2 size={20}/><span>Open periods</span><strong>{summary.openPeriods}</strong><small>Accounting date ranges</small></article><article><ShieldCheck size={20}/><span>Active tax codes</span><strong>{summary.activeTaxCodes}</strong><small>Validated account mappings</small></article></div>}
    <div className="onboarding-card"><div className="eyebrow">BUILD ON SOLID GROUND</div><h2>{summary ? 'Give your books a structure.' : 'Your organization workspace.'}</h2><p>{summary ? 'Set up your chart of accounts, accounting periods, and tax codes before recording financial activity.' : 'Manage your profile and keep your organization access up to date.'}</p>{summary && <NavLink className="button" to="/app/ledger">Open ledger setup<ArrowUpRight size={17}/></NavLink>}<div className="onboarding-meta"><span>Base currency <b>{data?.baseCurrency ?? '—'}</b></span><span>Your role <b>{data?.role ?? '—'}</b></span></div></div>
    {data && data.role !== 'ADMIN' && <div className="onboarding-card"><div className="eyebrow">CAPTURE & REVIEW</div><h2>Start with the source.</h2><p>Upload receipts and invoices for free local OCR, then check the extracted details against the original.</p><NavLink className="button" to="/app/documents">Open document inbox<ArrowUpRight size={17}/></NavLink></div>}
    {data && data.role !== 'ADMIN' && <div className="onboarding-card"><h2>Keep expense decisions moving.</h2><p>Create claims from reviewed documents and follow their approval history.</p><NavLink className="button" to="/app/expenses">Open expenses & approvals<ArrowUpRight size={17}/></NavLink></div>}
    <p className="footnote">Journals and a posted trial balance are available from Journals & posting. Bank CSV import and reconciliation are available from Banking & reconciliation. Expanded financial statements remain later work.</p>
  </section>
}
function SessionExpired() { const { clearExpired } = useAuth(); return <div className="center-card"><div className="eyebrow">SESSION ENDED</div><h1>Please sign in again</h1><p>Your session expired or access changed.</p><NavLink className="button" to="/login" onClick={clearExpired}>Return to sign in</NavLink></div> }

export default function App() {
  return <BrowserRouter><AuthProvider><Routes>
    <Route path="/login" element={<Login/>}/><Route path="/register" element={<Register/>}/><Route path="/verify-email" element={<VerifyEmail/>}/><Route path="/forgot-password" element={<ForgotPassword/>}/><Route path="/reset-password" element={<ResetPassword/>}/><Route path="/accept-invitation" element={<AcceptInvitation/>}/><Route path="/session-expired" element={<SessionExpired/>}/>
    <Route element={<Protected/>}><Route path="/organizations" element={<OrganizationList/>}/><Route element={<TenantRequired/>}><Route path="/app" element={<Shell/>}><Route index element={<Overview/>}/><Route path="ledger" element={<LedgerSetup/>}/><Route path="journals" element={<Journals/>}/><Route path="journals/new" element={<NewJournal/>}/><Route path="journals/:id" element={<JournalDetail/>}/><Route path="banking" element={<Banking/>}/><Route path="banking/:bank" element={<BankWorkspace/>}/><Route path="banking/:bank/imports/:id" element={<BankImportReview/>}/><Route path="banking/:bank/match" element={<BankMatch/>}/><Route path="banking/:bank/reconciliations/:id" element={<BankReconciliationDetail/>}/><Route path="documents" element={<Documents/>}/><Route path="documents/:id" element={<DocumentReview/>}/><Route path="expenses" element={<Expenses/>}/><Route path="expenses/new" element={<NewExpense/>}/><Route path="expenses/:id" element={<ExpenseDetail/>}/><Route path="expense-settings" element={<ExpenseSettings/>}/><Route path="organization" element={<OrganizationSettings/>}/><Route path="members" element={<Members/>}/><Route path="profile" element={<Profile/>}/></Route></Route></Route>
    <Route path="/access-denied" element={<div className="center-card"><h1>Access denied</h1><p>You do not have permission for this action.</p></div>}/><Route path="*" element={<Navigate to="/app" replace/>}/>
  </Routes></AuthProvider></BrowserRouter>
}
