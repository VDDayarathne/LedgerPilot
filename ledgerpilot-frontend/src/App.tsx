import { NotificationSettings } from './pages/NotificationSettings'
import { FinancialSettings } from './pages/FinancialSettings'
import { ApprovalWorkflows } from './pages/ApprovalWorkflows'
import { ExpenseForms } from './pages/ExpenseForms'
import { Configuration } from './pages/Configuration'
import { MasterData } from './pages/MasterData'
import { PageHeader, Alert } from './components/ui/Settings'
import { createBrowserRouter, createRoutesFromElements, RouterProvider, Navigate, NavLink, Outlet, Route, useLocation, useNavigate } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth/AuthContext'
import { lazy, Suspense, useEffect, useState } from 'react'
import { LayoutDashboard, BookOpen, Building2, Users, ShieldCheck, ArrowLeftRight, LogOut, ArrowUpRight, Files } from 'lucide-react'
import { api, errorMessage } from './api/client'
import { Brand } from './components/Brand'
import { ThemeToggle } from './components/ThemeToggle'
const Reports = lazy(() => import('./pages/Reports').then(module => ({default:module.Reports})))
import { LedgerSetup } from './pages/LedgerSetup'
import { Journals, NewJournal, JournalDetail } from './pages/Journals'
const Banking = lazy(() => import('./pages/Banking').then(module => ({default:module.Banking})))
const BankWorkspace = lazy(() => import('./pages/Banking').then(module => ({default:module.BankWorkspace})))
const BankImportReview = lazy(() => import('./pages/Banking').then(module => ({default:module.BankImportReview})))
const BankMatch = lazy(() => import('./pages/Banking').then(module => ({default:module.BankMatch})))
const BankReconciliationDetail = lazy(() => import('./pages/Banking').then(module => ({default:module.BankReconciliationDetail})))
import { Documents, DocumentReview } from './pages/Documents'
import { Expenses, NewExpense, ExpenseDetail, ExpenseSettings } from './pages/Expenses'
import { AcceptInvitation, ForgotPassword, Login, Members, OrganizationList, OrganizationSettings, Profile, Register, ResetPassword, VerifyEmail } from './pages/pages'
import './App.css'
import { Dialog } from './components/ui/Dialog'
import './components/ui/design-system.css'
import { Menu, PanelLeftClose, PanelLeftOpen, Settings2 } from 'lucide-react'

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
  const route = useLocation()
  useEffect(() => {
    const focusHeading = () => {
      const heading = document.querySelector<HTMLElement>('#main-content h1')
      if (!heading) return false
      heading.tabIndex = -1; heading.focus({preventScroll:true})
      document.title = `${heading.textContent} · LedgerPilot`
      return true
    }
    window.scrollTo({top:0})
    if (focusHeading()) return
    const observer = new MutationObserver(() => { if (focusHeading()) observer.disconnect() })
    observer.observe(document.getElementById('main-content') ?? document.body,{subtree:true,childList:true})
    return () => observer.disconnect()
  }, [route.pathname])
  const [mobileOpen, setMobileOpen] = useState(false)
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem('ledgerpilot.sidebar.collapsed') === 'true')
  const navigation = <nav aria-label="Main navigation" title="Main navigation"><NavLink to="/app" end aria-label="Overview" title="Overview"><LayoutDashboard size={18}/><span>Overview</span></NavLink>
    {ledger && <><NavLink to="/app/reports" aria-label="Financial activity" title="Financial activity"><LayoutDashboard size={18}/><span>Financial activity</span></NavLink><NavLink to="/app/ledger" aria-label="Ledger setup" title="Ledger setup"><BookOpen size={18}/><span>Ledger setup</span></NavLink><NavLink to="/app/journals" aria-label="Journals & posting" title="Journals & posting"><BookOpen size={18}/><span>Journals & posting</span></NavLink><NavLink to="/app/banking" aria-label="Banking & reconciliation" title="Banking & reconciliation"><ArrowLeftRight size={18}/><span>Banking & reconciliation</span></NavLink></>}
    {organization.role && organization.role !== 'ADMIN' && <NavLink to="/app/documents" aria-label="Document inbox" title="Document inbox"><Files size={18}/><span>Document inbox</span></NavLink>}
    {organization.role && organization.role !== 'ADMIN' && <NavLink to="/app/expenses" aria-label="Expenses & approvals" title="Expenses & approvals"><BookOpen size={18}/><span>Expenses & approvals</span></NavLink>}
    {admin && <NavLink to="/app/organization" aria-label="Organization" title="Organization"><Building2 size={18}/><span>Organization</span></NavLink>}
    {admin && <NavLink to="/app/members" aria-label="People & roles" title="People & roles"><Users size={18}/><span>People & roles</span></NavLink>}
    <NavLink to="/app/configuration" aria-label="Workspace settings" title="Workspace settings"><Settings2 size={18}/><span>Workspace settings</span></NavLink><NavLink to="/app/master-data" aria-label="Master data" title="Master data"><Building2 size={18}/><span>Master data</span></NavLink><NavLink to="/app/profile" aria-label="Profile & security" title="Profile & security"><ShieldCheck size={18}/><span>Profile & security</span></NavLink>
    <NavLink to="/organizations" aria-label="Switch organization" title="Switch organization"><ArrowLeftRight size={18}/><span>Switch organization</span></NavLink>
{ledger && organization.role !== "VIEWER" && <NavLink to="/app/expense-settings" aria-label="Expense settings" title="Expense settings"><Settings2 size={18}/><span>Expense settings</span></NavLink>}</nav>
  const signOut = () => logout().then(() => navigate('/login'))
  return <div className={`app-shell ${collapsed ? 'shell-collapsed' : ''}`}><a className="skip-link" href="#main-content">Skip to content</a>
    <aside><Brand/><div className="sidebar-caption">WORKSPACE</div>{navigation}<div className="sidebar-bottom"><ThemeToggle/><button className="ghost" onClick={signOut}><LogOut size={16}/>Sign out</button><small>Clarity for every financial decision.</small></div><button className="ghost shell-collapse" aria-label={collapsed ? 'Expand navigation' : 'Collapse navigation'} aria-expanded={!collapsed} onClick={() => setCollapsed(value => { localStorage.setItem('ledgerpilot.sidebar.collapsed', String(!value)); return !value })}>{collapsed ? <PanelLeftOpen size={18}/> : <PanelLeftClose size={18}/>}</button></aside>
    <main id="main-content"><header><button className="secondary compact shell-menu-toggle" aria-label="Open navigation" aria-haspopup="dialog" aria-expanded={mobileOpen} onClick={() => setMobileOpen(true)}><Menu size={20}/></button><span className="workspace-title"><span className="status-dot"/>{organization.name || 'Your workspace'}</span><div><small>{organization.role || 'ACTIVE WORKSPACE'}</small><strong>{user?.displayName}</strong></div></header><Suspense fallback={<section className="page" role="status"><span className="spinner"/> Loading workspace…</section>}><Outlet key={user?.activeTenantId}/></Suspense></main>
    <Dialog title="Workspace navigation" size="drawer" open={mobileOpen} onClose={() => setMobileOpen(false)}><div className="shell-nav-dialog" onClick={e => { if ((e.target as HTMLElement).closest('a')) setMobileOpen(false) }}>{navigation}<div className="shell-mobile-tools"><ThemeToggle/><button className="secondary" onClick={signOut}><LogOut size={16}/>Sign out</button></div></div></Dialog>
  </div>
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
  return <section className="page overview-page"><PageHeader eyebrow="WORKSPACE" title="Overview" description={data ? `Continue your work in ${data.name}.` : 'Loading your workspace…'}/>
    <Alert>{error}</Alert>
    <div className="overview-context"><span>Base currency <b>{data?.baseCurrency ?? '—'}</b></span><span>Your role <b>{data?.role ?? '—'}</b></span><span>Signed in as <b>{user?.displayName}</b></span></div>
    {!data&&!error&&<p role="status">Loading available workflows…</p>}
    <h2>Continue a workflow</h2><div className="workflow-directory">
    {data&&data.role!=='ADMIN'&&<><NavLink to="/app/documents"><Files size={20}/><span><strong>Capture and review documents</strong><small>Upload invoices and receipts, then verify local OCR against the original.</small></span><ArrowUpRight size={18}/></NavLink><NavLink to="/app/expenses"><BookOpen size={20}/><span><strong>Manage expenses and approvals</strong><small>Build claims from reviewed sources and follow approval decisions.</small></span><ArrowUpRight size={18}/></NavLink></>}
    {summary&&<><NavLink to="/app/journals"><BookOpen size={20}/><span><strong>Review journals and postings</strong><small>Prepare balanced entries and inspect posting and reversal history.</small></span><ArrowUpRight size={18}/></NavLink><NavLink to="/app/banking"><ArrowLeftRight size={20}/><span><strong>Reconcile bank activity</strong><small>Review statement imports and match movements to posted ledger lines.</small></span><ArrowUpRight size={18}/></NavLink><NavLink to="/app/reports"><LayoutDashboard size={20}/><span><strong>Inspect financial activity</strong><small>Explore real posted debit and credit movements by period and account.</small></span><ArrowUpRight size={18}/></NavLink></>}
    {data&&<NavLink to="/app/profile"><ShieldCheck size={20}/><span><strong>Account settings</strong><small>Manage your profile, sign-in security and sessions.</small></span><ArrowUpRight size={18}/></NavLink>}</div>
    {summary&&<section className="overview-ledger"><div><h2>Ledger readiness</h2><p>{summary.activeAccounts} active accounts · {summary.openPeriods} open periods · {summary.activeTaxCodes} active tax codes</p></div><NavLink className="button secondary" to="/app/ledger">Review ledger setup</NavLink></section>}
  </section>
}
function SessionExpired() { const { clearExpired } = useAuth(); return <RecoveryPage title="Please sign in again" description="Your session expired or access changed. Sign in to continue." to="/login" action="Return to sign in" onAction={clearExpired}/> }
function RecoveryPage({title,description,to,action,onAction}:{title:string;description:string;to:string;action:string;onAction?:()=>void}) {useEffect(()=>{document.title=`${title} · LedgerPilot`},[title]);return <div className="recovery-page"><Brand/><PageHeader title={title} description={description}/><NavLink className="button" to={to} onClick={onAction}>{action}</NavLink></div>}

function Root() { return <AuthProvider><Outlet/></AuthProvider> }
const router = createBrowserRouter(createRoutesFromElements(<Route element={<Root/>}>
    <Route path="/login" element={<Login/>}/><Route path="/register" element={<Register/>}/><Route path="/verify-email" element={<VerifyEmail/>}/><Route path="/forgot-password" element={<ForgotPassword/>}/><Route path="/reset-password" element={<ResetPassword/>}/><Route path="/accept-invitation" element={<AcceptInvitation/>}/><Route path="/session-expired" element={<SessionExpired/>}/>
    <Route element={<Protected/>}><Route path="/organizations" element={<OrganizationList/>}/><Route element={<TenantRequired/>}><Route path="/app" element={<Shell/>}><Route index element={<Overview/>}/><Route path="reports" element={<Reports/>}/><Route path="ledger" element={<LedgerSetup/>}/><Route path="financial-settings" element={<FinancialSettings/>}/><Route path="journals" element={<Journals/>}/><Route path="journals/new" element={<NewJournal/>}/><Route path="journals/:id" element={<JournalDetail/>}/><Route path="banking" element={<Banking/>}/><Route path="banking/:bank" element={<BankWorkspace/>}/><Route path="banking/:bank/imports/:id" element={<BankImportReview/>}/><Route path="banking/:bank/match" element={<BankMatch/>}/><Route path="banking/:bank/reconciliations/:id" element={<BankReconciliationDetail/>}/><Route path="documents" element={<Documents/>}/><Route path="documents/:id" element={<DocumentReview/>}/><Route path="expenses" element={<Expenses/>}/><Route path="expenses/new" element={<NewExpense/>}/><Route path="expenses/:id" element={<ExpenseDetail/>}/><Route path="approval-workflows" element={<ApprovalWorkflows/>}/><Route path="expense-forms" element={<ExpenseForms/>}/><Route path="expense-settings" element={<ExpenseSettings/>}/><Route path="notification-settings" element={<NotificationSettings/>}/><Route path="organization" element={<OrganizationSettings/>}/><Route path="members" element={<Members/>}/><Route path="configuration" element={<Configuration/>}/><Route path="master-data" element={<MasterData/>}/><Route path="profile" element={<Profile/>}/></Route></Route></Route>
    <Route path="/access-denied" element={<RecoveryPage title="Access denied" description="Your current role cannot perform this action. Return to your workspace or contact its owner." to="/app" action="Return to workspace"/>}/><Route path="*" element={<RecoveryPage title="Page not found" description="This address does not match a LedgerPilot page. Return to your workspace to continue." to="/app" action="Return to workspace"/>}/>
  </Route>))
export default function App() { return <RouterProvider router={router}/> }
