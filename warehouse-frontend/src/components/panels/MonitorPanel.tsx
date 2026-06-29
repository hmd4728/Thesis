import { useStore } from '../../store/useStore';
import { Route, Eye, EyeOff } from 'lucide-react';

const VEHICLE_COLORS = ['#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#10b981', '#f97316'];

export function MonitorPanel() {
  const { simulationPaths, showAllPaths, setShowAllPaths,
    selectedVehiclePath, setSelectedVehiclePath, vehicles } = useStore();

  const hasSimulation = simulationPaths.length > 0;

  return (
    <div className="p-4 space-y-4 overflow-y-auto h-full">
      <h2 className="text-lg font-bold text-slate-800 flex items-center gap-2">
        <Route size={20} /> Monitor Paths
      </h2>

      {!hasSimulation ? (
        <p className="text-sm text-slate-400">Run a simulation from Picking Plans first.</p>
      ) : (
        <>
          <button
            onClick={() => { setShowAllPaths(!showAllPaths); setSelectedVehiclePath(null); }}
            className={`w-full flex items-center justify-center gap-2 px-4 py-2 rounded-lg font-medium text-sm transition-colors ${
              showAllPaths ? 'bg-indigo-600 text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            {showAllPaths ? <EyeOff size={16} /> : <Eye size={16} />}
            {showAllPaths ? 'Hide All Paths' : 'Show All Paths'}
          </button>

          <div className="space-y-2">
            <h3 className="text-xs text-slate-500 uppercase tracking-wide font-semibold">Individual Vehicles</h3>
            {vehicles.map((v, i) => {
              const simV = simulationPaths.find(sv => sv.code === v.code);
              if (!simV) return null;
              const totalConflicts = simV.conflicts?.flat().length || 0;
              const isSelected = selectedVehiclePath === v.code;

              return (
                <div key={v.code}
                  className={`border rounded-lg p-3 cursor-pointer transition-colors ${
                    isSelected ? 'border-indigo-400 bg-indigo-50' : 'border-slate-200 bg-white hover:bg-slate-50'
                  }`}
                  onClick={() => { setSelectedVehiclePath(isSelected ? null : v.code); setShowAllPaths(false); }}
                >
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <div className="w-3 h-3 rounded-full" style={{ backgroundColor: VEHICLE_COLORS[i % VEHICLE_COLORS.length] }} />
                      <span className="font-mono text-sm font-semibold text-slate-700">{v.code}</span>
                    </div>
                    <div className="flex items-center gap-3 text-xs text-slate-500">
                      <span>{simV.path.length} steps</span>
                      {totalConflicts > 0 && (
                        <span className="bg-red-100 text-red-600 px-1.5 py-0.5 rounded-full font-semibold">
                          {totalConflicts} conflicts
                        </span>
                      )}
                    </div>
                  </div>
                  <div className="mt-1 text-xs text-slate-400">
                    Cartons: {simV.job.cartons.length} | Moves: {simV.path.filter(s => s.action === 'move').length} | Stops: {simV.path.filter(s => s.action === 'stop').length}
                  </div>
                </div>
              );
            })}
          </div>
        </>
      )}
    </div>
  );
}
