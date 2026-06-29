import { useState } from 'react';
import { useStore } from '../../store/useStore';
import { Truck, Focus, Plus, Pencil, Trash2, X, Check, ClipboardCheck, Flag, Upload } from 'lucide-react';
import { api, mapActiveJobsToSimulation } from '../../api/client';
import { errorText, toast } from '../../utils/toast';

const STATUS_STYLES: Record<string, { bg: string; text: string }> = {
  idle: { bg: 'bg-slate-100', text: 'text-slate-600' },
  available: { bg: 'bg-emerald-100', text: 'text-emerald-700' },
  picking: { bg: 'bg-blue-100', text: 'text-blue-700' },
  dropping_off: { bg: 'bg-green-100', text: 'text-green-700' },
  done: { bg: 'bg-purple-100', text: 'text-purple-700' },
  maintenance: { bg: 'bg-amber-100', text: 'text-amber-700' },
  offline: { bg: 'bg-slate-200', text: 'text-slate-500' },
};

export function VehiclesPanel() {
  const { vehicles, simulationPaths, followVehicle, setFollowVehicle,
    setSelectedVehiclePath, setShowAllPaths, setVehicles, setSimulationPaths, setTotalSteps, setCurrentStep, setApiStatus, layout } = useStore();

  const [showAdd, setShowAdd] = useState(false);
  const [editingCode, setEditingCode] = useState<string | null>(null);
  const [newVehicle, setNewVehicle] = useState({ code: '', startX: 0, startY: 0 });
  const [editData, setEditData] = useState({ code: '', startX: 0, startY: 0 });
  const [busy, setBusy] = useState(false);

  const suggestCode = () => {
    const nums = vehicles.map(v => parseInt(v.code.replace(/\D/g, ''))).filter(n => !isNaN(n));
    const next = nums.length > 0 ? Math.max(...nums) + 1 : 1;
    return `VE${String(next).padStart(4, '0')}`;
  };

  const refreshVehicles = async () => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    const next = await api.vehicles(layout.id);
    setVehicles(next);
    const activePaths = mapActiveJobsToSimulation(next);
    if (activePaths.length > 0) {
      setSimulationPaths(activePaths);
      setTotalSteps(Math.max(...activePaths.map(v => v.path.length)));
      setCurrentStep(0);
    }
  };

  const handleAdd = async () => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    const code = newVehicle.code || suggestCode();
    if (vehicles.some(v => v.code === code)) {
      toast.error('Vehicle code already exists.');
      return;
    }
    setBusy(true);
    try {
      const created = await api.createVehicle({ code, startPos: { x: newVehicle.startX, y: newVehicle.startY } }, layout.id);
      setVehicles([created, ...vehicles]);
      setNewVehicle({ code: '', startX: 0, startY: 0 });
      setShowAdd(false);
      setApiStatus('connected');
      toast.success(`Created vehicle ${created.code}.`);
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  const handleStartEdit = (v: typeof vehicles[0]) => {
    setEditingCode(v.code);
    setEditData({ code: v.code, startX: v.startPos.x, startY: v.startPos.y });
  };

  const handleSaveEdit = async () => {
    if (!editingCode) return;
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    const vehicle = vehicles.find(v => v.code === editingCode);
    if (!vehicle?.id) return;
    setBusy(true);
    try {
      const updated = await api.updateVehicle(vehicle.id, {
        code: editData.code,
        startPos: { x: editData.startX, y: editData.startY },
      }, layout.id);
      setVehicles(vehicles.map(v => v.id === vehicle.id ? updated : v));
      setEditingCode(null);
      setApiStatus('connected');
      toast.success(`Updated vehicle ${updated.code}.`);
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (code: string) => {
    if (confirm(`Delete vehicle ${code}?`)) {
      const vehicle = vehicles.find(v => v.code === code);
      if (!vehicle?.id) return;
      setBusy(true);
      try {
        await api.deleteVehicle(vehicle.id);
        setVehicles(vehicles.filter(v => v.id !== vehicle.id));
        setApiStatus('connected');
        toast.success(`Deleted vehicle ${code}.`);
      } catch (err) {
        const message = errorText(err);
        setApiStatus('error', message);
        toast.error(message);
      } finally {
        setBusy(false);
      }
    }
  };

  const handlePick = async (code: string, cartonId: string) => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    setBusy(true);
    try {
      await api.updatePickProgress(layout.id, code, cartonId);
      await refreshVehicles();
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  const handleUploadVehicles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    setBusy(true);
    try {
      const imported = await api.uploadVehicles(file, layout.id);
      setVehicles(imported);
      toast.success('Vehicles imported.');
    } catch (err) {
      toast.error(`Error importing vehicles: ${errorText(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const handleFinish = async (code: string) => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    setBusy(true);
    try {
      await api.finishJob(layout.id, code);
      await refreshVehicles();
      setApiStatus('connected');
      toast.success(`Finished job for ${code}.`);
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="p-4 space-y-4 overflow-y-auto h-full">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-bold text-slate-800 flex items-center gap-2">
          <Truck size={20} /> Vehicles
        </h2>
        <div className="flex items-center gap-2">
          <label className="text-xs px-2 py-1 bg-slate-100 hover:bg-slate-200 rounded cursor-pointer flex items-center gap-1">
            <Upload size={14} /> Import
            <input type="file" accept=".json" className="hidden" onChange={handleUploadVehicles} />
          </label>
          <button onClick={() => { setShowAdd(!showAdd); setNewVehicle({ code: suggestCode(), startX: 0, startY: 0 }); }} disabled={busy}
            className="flex items-center gap-1 text-xs bg-indigo-600 disabled:bg-slate-300 text-white px-2.5 py-1.5 rounded-lg hover:bg-indigo-700">
            <Plus size={12} /> Add Vehicle
          </button>
        </div>
      </div>

      {showAdd && (
        <div className="border border-indigo-200 rounded-lg p-3 bg-indigo-50 space-y-2">
          <p className="text-xs font-semibold text-indigo-700">New Vehicle</p>
          <input placeholder="Code (e.g. VE0007)" value={newVehicle.code}
            onChange={e => setNewVehicle(v => ({ ...v, code: e.target.value }))}
            className="w-full text-xs border border-slate-200 rounded px-2 py-1.5 focus:outline-none focus:ring-1 focus:ring-indigo-400 font-mono" />
          <div className="grid grid-cols-2 gap-2">
            <div className="flex items-center gap-2">
              <label className="text-xs text-slate-600">Start X</label>
              <input type="number" value={newVehicle.startX} min={0}
                onChange={e => setNewVehicle(v => ({ ...v, startX: parseInt(e.target.value) || 0 }))}
                className="w-16 text-xs border border-slate-200 rounded px-2 py-1.5 text-right focus:outline-none focus:ring-1 focus:ring-indigo-400" />
            </div>
            <div className="flex items-center gap-2">
              <label className="text-xs text-slate-600">Start Y</label>
              <input type="number" value={newVehicle.startY} min={0}
                onChange={e => setNewVehicle(v => ({ ...v, startY: parseInt(e.target.value) || 0 }))}
                className="w-16 text-xs border border-slate-200 rounded px-2 py-1.5 text-right focus:outline-none focus:ring-1 focus:ring-indigo-400" />
            </div>
          </div>
          <div className="flex gap-2">
            <button onClick={handleAdd} disabled={busy} className="flex items-center gap-1 text-xs bg-indigo-600 disabled:bg-slate-300 text-white px-3 py-1.5 rounded hover:bg-indigo-700"><Check size={12} /> Add</button>
            <button onClick={() => setShowAdd(false)} className="flex items-center gap-1 text-xs bg-slate-200 text-slate-600 px-3 py-1.5 rounded hover:bg-slate-300"><X size={12} /> Cancel</button>
          </div>
        </div>
      )}

      {vehicles.length === 0 ? (
        <p className="text-sm text-slate-400">No vehicles loaded. Import JSON or add manually.</p>
      ) : (
        <div className="space-y-2">
          {vehicles.map((v, i) => {
            const simV = simulationPaths.find(sv => sv.code === v.code);
            const status = simV ? (simV.path.length > 0 ? 'picking' : 'idle') : v.status;
            const style = STATUS_STYLES[status] || STATUS_STYLES.idle;
            const cartonCount = simV?.job.cartons.length || 0;
            const stepCount = simV?.path.length || 0;
            const isEditing = editingCode === v.code;

            return (
              <div key={v.code} className={`border border-slate-200 rounded-lg p-3 bg-white ${followVehicle === v.code ? 'ring-2 ring-indigo-400' : ''}`}>
                {isEditing ? (
                  <div className="space-y-2">
                    <input value={editData.code} onChange={e => setEditData(d => ({ ...d, code: e.target.value }))}
                      className="w-full text-xs border border-slate-300 rounded px-2 py-1 font-mono focus:outline-none focus:ring-1 focus:ring-indigo-400" />
                    <div className="grid grid-cols-2 gap-2">
                      <div className="flex items-center gap-1">
                        <label className="text-[10px] text-slate-500">X</label>
                        <input type="number" value={editData.startX} onChange={e => setEditData(d => ({ ...d, startX: parseInt(e.target.value) || 0 }))}
                          className="w-14 text-xs border border-slate-300 rounded px-1 py-0.5 text-right" />
                      </div>
                      <div className="flex items-center gap-1">
                        <label className="text-[10px] text-slate-500">Y</label>
                        <input type="number" value={editData.startY} onChange={e => setEditData(d => ({ ...d, startY: parseInt(e.target.value) || 0 }))}
                          className="w-14 text-xs border border-slate-300 rounded px-1 py-0.5 text-right" />
                      </div>
                    </div>
                    <div className="flex gap-2">
                      <button onClick={handleSaveEdit} className="flex items-center gap-1 text-[10px] bg-green-600 text-white px-2 py-1 rounded hover:bg-green-700"><Check size={10} /> Save</button>
                      <button onClick={() => setEditingCode(null)} className="flex items-center gap-1 text-[10px] bg-slate-200 text-slate-600 px-2 py-1 rounded hover:bg-slate-300"><X size={10} /> Cancel</button>
                    </div>
                  </div>
                ) : (
                  <>
                    <div className="flex items-center justify-between mb-2">
                      <div className="flex items-center gap-2">
                        <div className="w-3 h-3 rounded-full" style={{
                          backgroundColor: ['#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#10b981', '#f97316'][i % 6]
                        }} />
                        <span className="font-mono font-semibold text-sm text-slate-800">{v.code}</span>
                      </div>
                      <div className="flex items-center gap-1">
                        <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${style.bg} ${style.text}`}>
                          {status.toUpperCase()}
                        </span>
                        <button onClick={() => handleStartEdit(v)} className="p-1 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded" title="Edit"><Pencil size={12} /></button>
                        <button onClick={() => handleDelete(v.code)} className="p-1 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded" title="Delete"><Trash2 size={12} /></button>
                      </div>
                    </div>
                    <div className="text-xs text-slate-500 space-y-0.5">
                      <div>Start: ({v.startPos.x}, {v.startPos.y})</div>
                      {cartonCount > 0 && <div>Cartons: {cartonCount}</div>}
                      {stepCount > 0 && <div>Path steps: {stepCount}</div>}
                      {v.job?.cartons?.length ? <div>Picked: {v.job.cartons.filter(c => c.isPicked).length}/{v.job.cartons.length}</div> : null}
                    </div>
                    <div className="flex gap-2 mt-2">
                      <button
                        onClick={() => setFollowVehicle(followVehicle === v.code ? null : v.code)}
                        className={`flex items-center gap-1 text-xs px-2 py-1 rounded ${
                          followVehicle === v.code ? 'bg-indigo-100 text-indigo-700' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                        }`}
                      >
                        <Focus size={12} />
                        {followVehicle === v.code ? 'Unfollow' : 'Follow'}
                      </button>
                      {simV && (
                        <button
                          onClick={() => { setSelectedVehiclePath(v.code); setShowAllPaths(false); }}
                          className="flex items-center gap-1 text-xs px-2 py-1 rounded bg-slate-100 text-slate-600 hover:bg-slate-200"
                        >
                          View Path
                        </button>
                      )}
                    </div>
                    {v.job?.isActive && (
                      <div className="mt-2 border-t border-slate-100 pt-2 space-y-2">
                        <div className="flex flex-wrap gap-1">
                          {v.job.cartons.map(c => (
                            <button
                              key={c.id}
                              disabled={busy || c.isPicked}
                              onClick={() => handlePick(v.code, c.id)}
                              className={`flex items-center gap-1 text-[10px] px-2 py-1 rounded ${
                                c.isPicked ? 'bg-emerald-100 text-emerald-700' : 'bg-amber-100 text-amber-700 hover:bg-amber-200'
                              }`}
                            >
                              <ClipboardCheck size={10} /> {c.id.slice(0, 6)}
                            </button>
                          ))}
                        </div>
                        <button
                          disabled={busy}
                          onClick={() => handleFinish(v.code)}
                          className="flex items-center gap-1 text-xs px-2 py-1 rounded bg-emerald-600 text-white hover:bg-emerald-700 disabled:bg-slate-300"
                        >
                          <Flag size={12} /> Finish Job
                        </button>
                      </div>
                    )}
                  </>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
