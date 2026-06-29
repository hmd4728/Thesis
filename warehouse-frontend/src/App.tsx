import { useEffect, useState } from 'react';
import { Toolbar } from './components/Toolbar';
import { ToastViewport } from './components/ToastViewport';
import { SimulationExperience } from './components/Simulation3D/SimulationExperience';
import { WarehousePanel } from './components/panels/WarehousePanel';
import { InventoryDashboard } from './components/panels/InventoryDashboard';
import { OrdersPanel } from './components/panels/OrdersPanel';
import { VehiclesPanel } from './components/panels/VehiclesPanel';
import { PickingPlansPanel } from './components/panels/PickingPlansPanel';
import { MonitorPanel } from './components/panels/MonitorPanel';
import { DashboardPanel } from './components/panels/DashboardPanel';
import { useStore } from './store/useStore';
import { api } from './api/client';
import { Lock, LogIn, UserPlus } from 'lucide-react';

function SidePanel() {
  const activePanel = useStore(s => s.activePanel);
  if (!activePanel) return null;

  const panels: Record<string, React.ReactNode> = {
    warehouse: <WarehousePanel />,
    vehicles: <VehiclesPanel />,
    plans: <PickingPlansPanel />,
    monitor: <MonitorPanel />,
  };

  if (!panels[activePanel]) return null;

  return (
    <div className="w-80 bg-white border-r border-slate-200 flex flex-col overflow-hidden shrink-0 shadow-sm">
      {panels[activePanel]}
    </div>
  );
}

const FULL_SCREEN_PANELS = new Set(['inventory', 'orders', 'dashboard']);

function FullScreenPanel() {
  const activePanel = useStore(s => s.activePanel);
  const panels: Record<string, React.ReactNode> = {
    inventory: <InventoryDashboard />,
    orders: (
      <div className="h-full overflow-y-auto bg-white">
        <div className="max-w-5xl mx-auto">
          <OrdersPanel />
        </div>
      </div>
    ),
    dashboard: <DashboardPanel />,
  };
  return (
    <div className="flex-1 overflow-hidden">
      {panels[activePanel!]}
    </div>
  );
}

function AuthGate() {
  const setSession = useStore(s => s.setSession);
  const setApiStatus = useStore(s => s.setApiStatus);
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('Warehouse Admin');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const session = mode === 'login'
        ? await api.login(username, password)
        : await api.register(username, password, fullName);
      api.saveSession(session);
      setSession(session);
      setApiStatus('connected');
    } catch (err) {
      const message = (err as Error).message;
      setError(message);
      setApiStatus('error', message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="h-screen w-screen flex items-center justify-center bg-slate-900">
      <form onSubmit={submit} className="w-[360px] bg-white border border-slate-200 rounded-lg shadow-xl p-5 space-y-4">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded bg-slate-800 text-white flex items-center justify-center"><Lock size={18} /></div>
          <div>
            <h1 className="text-lg font-bold text-slate-800">Warehouse Control</h1>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-1 rounded bg-slate-100 p-1">
          <button type="button" onClick={() => setMode('login')} className={`text-xs rounded px-3 py-2 ${mode === 'login' ? 'bg-white shadow text-slate-800' : 'text-slate-500'}`}>Login</button>
          <button type="button" onClick={() => setMode('register')} className={`text-xs rounded px-3 py-2 ${mode === 'register' ? 'bg-white shadow text-slate-800' : 'text-slate-500'}`}>Register</button>
        </div>

        {mode === 'register' && (
          <input value={fullName} onChange={e => setFullName(e.target.value)} placeholder="Full name"
            className="w-full text-sm border border-slate-200 rounded px-3 py-2 focus:outline-none focus:ring-1 focus:ring-indigo-400" />
        )}
        <input value={username} onChange={e => setUsername(e.target.value)} placeholder="Username"
          className="w-full text-sm border border-slate-200 rounded px-3 py-2 focus:outline-none focus:ring-1 focus:ring-indigo-400" />
        <input type="password" value={password} onChange={e => setPassword(e.target.value)} placeholder="Password"
          className="w-full text-sm border border-slate-200 rounded px-3 py-2 focus:outline-none focus:ring-1 focus:ring-indigo-400" />

        {error && <div className="text-xs text-red-600 bg-red-50 border border-red-100 rounded px-3 py-2">{error}</div>}

        <button disabled={busy || !username || !password}
          className="w-full flex items-center justify-center gap-2 bg-indigo-600 hover:bg-indigo-700 disabled:bg-slate-300 text-white px-4 py-2.5 rounded-lg text-sm font-medium">
          {mode === 'login' ? <LogIn size={16} /> : <UserPlus size={16} />}
          {busy ? 'Connecting...' : mode === 'login' ? 'Login' : 'Create Account'}
        </button>
      </form>
    </div>
  );
}

export default function App() {
  const session = useStore(s => s.session);
  const setSession = useStore(s => s.setSession);
  const setApiStatus = useStore(s => s.setApiStatus);
  const activePanel = useStore(s => s.activePanel);

  useEffect(() => {
    const stored = api.getStoredSession();
    if (stored) {
      setSession(stored);
      setApiStatus('connected');
    }
    // No dev bypass: a real session is required so backend writes carry a valid
    // JWT. Auto-loading demoData would also pollute the store, making the
    // warehouse appear populated even when the user has not uploaded a layout.
  }, [setSession, setApiStatus]);

  useEffect(() => {
    const onExpired = () => {
      setSession(null);
      setApiStatus('offline', 'Session expired. Please log in again.');
    };
    window.addEventListener('warehouse.auth.session-expired', onExpired);
    return () => window.removeEventListener('warehouse.auth.session-expired', onExpired);
  }, [setSession, setApiStatus]);

  if (!session) return <AuthGate />;

  const isFullScreen = activePanel !== null && FULL_SCREEN_PANELS.has(activePanel);

  return (
    <div className="h-screen w-screen flex overflow-hidden bg-slate-100">
      <Toolbar />
      {isFullScreen ? (
        <FullScreenPanel />
      ) : (
        <>
          <SidePanel />
          <div className="flex-1 relative overflow-hidden">
            <SimulationExperience />
          </div>
        </>
      )}
      <ToastViewport />
    </div>
  );
}
