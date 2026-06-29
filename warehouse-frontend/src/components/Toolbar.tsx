import { useStore } from '../store/useStore';
import type { ActivePanel } from '../types';
import { Package, ShoppingCart, Truck, BarChart3, Route, LogOut, Warehouse, LayoutDashboard } from 'lucide-react';
import { api } from '../api/client';

const MENU_ITEMS: { id: ActivePanel; label: string; icon: React.ReactNode }[] = [
  { id: 'warehouse', label: 'Warehouse', icon: <Warehouse size={20} /> },
  { id: 'inventory', label: 'Inventory', icon: <Package size={20} /> },
  { id: 'orders', label: 'Orders', icon: <ShoppingCart size={20} /> },
  { id: 'vehicles', label: 'Vehicles', icon: <Truck size={20} /> },
  { id: 'plans', label: 'Plans', icon: <BarChart3 size={20} /> },
  { id: 'monitor', label: 'Monitor', icon: <Route size={20} /> },
  { id: 'dashboard', label: 'Dashboard', icon: <LayoutDashboard size={20} /> },
];

export function Toolbar() {
  const { activePanel, setActivePanel, setSession, setApiStatus } = useStore();

  const logout = () => {
    api.clearSession();
    setSession(null);
    setApiStatus('offline');
  };

  return (
    <div className="w-16 bg-slate-800 flex flex-col items-center py-4 gap-1 shrink-0">
      <div className="text-white font-bold text-xs mb-4 text-center leading-tight">
        <div className="text-indigo-400 text-lg">WH</div>
        <div className="text-slate-400 text-[8px]">CTRL</div>
      </div>
      {MENU_ITEMS.map(item => {
        const isActive = activePanel === item.id;
        return (
          <button
            key={item.id}
            onClick={() => setActivePanel(isActive ? null : item.id)}
            className={`w-12 h-12 rounded-lg flex flex-col items-center justify-center gap-0.5 transition-colors ${
              isActive
                ? 'bg-indigo-600 text-white'
                : 'text-slate-400 hover:text-white hover:bg-slate-700'
            }`}
            title={item.label}
          >
            {item.icon}
            <span className="text-[9px] font-medium">{item.label}</span>
          </button>
        );
      })}
      <div className="flex-1" />
      <button
        onClick={logout}
        className="w-12 h-12 rounded-lg flex items-center justify-center text-slate-400 hover:text-white hover:bg-slate-700"
        title="Logout"
      >
        <LogOut size={20} />
      </button>
    </div>
  );
}
