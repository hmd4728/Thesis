import { useCallback, useEffect, useMemo, useState } from 'react';
import { useStore } from '../../store/useStore';
import type { AlgoMetrics, AlgoResult, PreviewResult, SchedulerPolicy } from '../../types';
import { BarChart3, Play, Loader2, CalendarClock, RefreshCw, Send, SlidersHorizontal, Trophy } from 'lucide-react';
import { api, mapActiveJobsToSimulation } from '../../api/client';
import { errorText, toast } from '../../utils/toast';

type PlanAlgo = 'ca' | 'cbs' | 'eecbs';

interface PlanOption {
  algo: PlanAlgo;
  title: string;
  label: string;
  metrics: AlgoMetrics;
  vehicles: number;
  score: number;
  color: string;
}

function optionScore(metrics: AlgoMetrics) {
  const time = metrics.estimatedPickingTime || Number.MAX_SAFE_INTEGER;
  const idle = metrics.idleSteps ?? Number.MAX_SAFE_INTEGER / 100;
  const path = metrics.totalPathLength || Number.MAX_SAFE_INTEGER / 100;
  const constraints = metrics.totalConstraintsAdded ?? 0;
  return time * 1_000_000 + path * 10_000 + idle * 10 + constraints;
}

function planOptionsFromPreview(result: PreviewResult | null): PlanOption[] {
  if (!result) return [];
  const options: PlanOption[] = [
    {
      algo: 'ca',
      title: 'Cooperative A*',
      label: 'CA*',
      metrics: result.cooperativeAStarResult.metrics,
      vehicles: result.cooperativeAStarResult.vehicles.length,
      score: optionScore(result.cooperativeAStarResult.metrics),
      color: 'bg-blue-50 border-blue-200',
    },
    {
      algo: 'cbs',
      title: 'Conflict-Based Search',
      label: 'CBS',
      metrics: result.cbsResult.metrics,
      vehicles: result.cbsResult.vehicles.length,
      score: optionScore(result.cbsResult.metrics),
      color: 'bg-green-50 border-green-200',
    },
  ];

  if (result.eecbsResult) {
    options.push({
      algo: 'eecbs',
      title: 'Explicit Estimation CBS',
      label: 'EECBS',
      metrics: result.eecbsResult.metrics,
      vehicles: result.eecbsResult.vehicles.length,
      score: optionScore(result.eecbsResult.metrics),
      color: 'bg-purple-50 border-purple-200',
    });
  }

  return [...options].sort((a, b) => a.score - b.score);
}

export function PickingPlansPanel() {
  const { orders, vehicles, layout, waves, schedulerPolicy, setWaves, setSchedulerPolicy, setVehicles, previewResult, setPreviewResult,
    isComputingPreview, setIsComputingPreview,
    setSelectedAlgorithm, setSimulationPaths, setTotalSteps, setCurrentStep, setIsPlaying, setApiStatus,
    setIsLiveExecution, resetLiveExecution } = useStore();

  const pendingOrders = orders.filter(o => o.status === 'pending' && (!layout?.id || o.layoutId === layout.id));
  const availableVehicles = vehicles.filter(v => v.status === 'available' || v.status === 'idle');
  const [selectedWaveId, setSelectedWaveId] = useState('');
  const [selectedOrderIds, setSelectedOrderIds] = useState<string[]>([]);
  const [selectedVehicleIds, setSelectedVehicleIds] = useState<string[]>([]);
  const [policyDraft, setPolicyDraft] = useState<SchedulerPolicy>({ enabled: false, maxOrdersPerWave: 5, maxVehiclesPerWave: 4, autoPreview: true });
  const layoutWaves = useMemo(() => waves.filter(w => !layout?.id || w.layoutId === layout.id), [layout?.id, waves]);
  const activeWave = useMemo(() => layoutWaves.find(w => w.id === selectedWaveId) || layoutWaves[0], [layoutWaves, selectedWaveId]);
  const planOptions = useMemo(() => planOptionsFromPreview(previewResult), [previewResult]);
  const recommendedPlan = planOptions[0];
  const baselineConflicts = previewResult?.noConflictResult.conflictsToResolve.length ?? 0;

  useEffect(() => {
    if (schedulerPolicy) setPolicyDraft(schedulerPolicy);
  }, [schedulerPolicy]);

  const refreshWaves = useCallback(async () => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    try {
      const [waveData, vehicleData, policy] = await Promise.all([api.waves(), api.vehicles(layout.id), api.schedulerPolicy()]);
      setWaves(waveData);
      setVehicles(vehicleData);
      setSchedulerPolicy(policy);
      const firstLayoutWave = waveData.find(w => w.layoutId === layout.id);
      if (!selectedWaveId && firstLayoutWave) setSelectedWaveId(firstLayoutWave.id);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    }
  }, [layout?.id, selectedWaveId, setWaves, setVehicles, setSchedulerPolicy, setApiStatus]);

  useEffect(() => {
    if (waves.length === 0) void refreshWaves();
  }, [waves.length, refreshWaves]);

  const toggle = (id: string, selected: string[], setSelected: (ids: string[]) => void) => {
    setSelected(selected.includes(id) ? selected.filter(v => v !== id) : [...selected, id]);
  };

  const handleCreateWave = async () => {
    if (selectedOrderIds.length === 0) return;
    setIsComputingPreview(true);
    try {
      const wave = await api.createWave(selectedOrderIds, selectedVehicleIds);
      const next = [wave, ...waves];
      setWaves(next);
      setSelectedWaveId(wave.id);
      setSelectedOrderIds([]);
      setSelectedVehicleIds([]);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setIsComputingPreview(false);
    }
  };

  const handleOverrideWave = async () => {
    if (!activeWave || selectedOrderIds.length === 0) return;
    setIsComputingPreview(true);
    try {
      const wave = await api.overrideWave(activeWave.id, selectedOrderIds, selectedVehicleIds);
      setWaves(waves.map(w => w.id === wave.id ? wave : w));
      setSelectedOrderIds([]);
      setSelectedVehicleIds([]);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setIsComputingPreview(false);
    }
  };

  const handleComputePreview = useCallback(async () => {
    if (!activeWave) return;

    setIsComputingPreview(true);
    setPreviewResult(null);
    try {
      const result = activeWave.status === 'DRAFT'
        ? await api.previewWave(activeWave.id)
        : await api.getWavePreviews(activeWave.id);
      if (!result) {
        throw new Error(`No stored preview found for ${activeWave.code}.`);
      }
      setPreviewResult(result);
      await refreshWaves();
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(`Error computing plans: ${message}`);
    } finally {
      setIsComputingPreview(false);
    }
  }, [activeWave, setPreviewResult, setIsComputingPreview, setApiStatus, refreshWaves]);

  const handleStartSimulation = useCallback((algo: 'ca' | 'cbs' | 'eecbs') => {
    if (!previewResult) return;
    const result: AlgoResult | undefined = algo === 'ca' ? previewResult.cooperativeAStarResult : algo === 'cbs' ? previewResult.cbsResult : previewResult.eecbsResult;
    if (!result) return;
    resetLiveExecution();
    setSelectedAlgorithm(algo);
    setSimulationPaths(result.vehicles);
    const maxSteps = Math.max(...result.vehicles.map(v => v.path.length));
    setTotalSteps(maxSteps);
    setCurrentStep(0);
    setIsPlaying(false);
  }, [previewResult, resetLiveExecution, setSelectedAlgorithm, setSimulationPaths, setTotalSteps, setCurrentStep, setIsPlaying]);

  const handleStartPicking = async (algo: 'ca' | 'cbs' | 'eecbs') => {
    if (!activeWave) return;
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    setIsComputingPreview(true);
    try {
      await api.startPicking(activeWave.id, algo);
      const nextVehicles = await api.vehicles(layout.id);
      setVehicles(nextVehicles);
      const activePaths = mapActiveJobsToSimulation(nextVehicles);
      resetLiveExecution();
      setIsLiveExecution(true);
      setSimulationPaths(activePaths);
      setSelectedAlgorithm(algo);
      setTotalSteps(activePaths.length ? Math.max(...activePaths.map(v => v.path.length)) : 0);
      setCurrentStep(0);
      setIsPlaying(false);
      await refreshWaves();
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setIsComputingPreview(false);
    }
  };

  const savePolicy = async () => {
    try {
      const saved = await api.saveSchedulerPolicy(policyDraft);
      setSchedulerPolicy(saved);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    }
  };

  const runScheduler = async () => {
    setIsComputingPreview(true);
    try {
      const result = await api.runScheduler();
      toast.info(result.message);
      await refreshWaves();
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setIsComputingPreview(false);
    }
  };

  const canCompute = layout && activeWave;

  return (
    <div className="p-4 space-y-4 overflow-y-auto h-full">
      <h2 className="text-lg font-bold text-slate-800 flex items-center gap-2">
        <BarChart3 size={20} /> Picking Plans
      </h2>

      <div className="border border-slate-200 rounded-lg p-3 bg-white space-y-2">
        <div className="flex items-center justify-between">
          <h3 className="text-xs font-bold text-slate-700 flex items-center gap-1"><CalendarClock size={14} /> Waves</h3>
          <button onClick={refreshWaves} className="p-1 rounded hover:bg-slate-100 text-slate-500" title="Refresh"><RefreshCw size={14} /></button>
        </div>
        <select value={activeWave?.id || ''} onChange={e => setSelectedWaveId(e.target.value)}
          className="w-full text-xs border border-slate-200 rounded px-2 py-1.5 focus:outline-none focus:ring-1 focus:ring-indigo-400">
          {layoutWaves.map(w => <option key={w.id} value={w.id}>{w.code} - {w.status} - {w.numberOfOrders} orders</option>)}
        </select>
        {activeWave && (
          <div className="text-xs text-slate-500">
            Vehicles: {activeWave.selectedVehicleCodes.length ? activeWave.selectedVehicleCodes.join(', ') : 'auto'}
          </div>
        )}
      </div>

      <div className="border border-slate-200 rounded-lg p-3 bg-white space-y-2">
        <h3 className="text-xs font-bold text-slate-700">Manual Wave Selection</h3>
        <div className="max-h-28 overflow-y-auto border border-slate-100 rounded">
          {pendingOrders.map(o => (
            <label key={o.id} className="flex items-center gap-2 px-2 py-1 text-xs border-b border-slate-50">
              <input type="checkbox" checked={selectedOrderIds.includes(o.id)} onChange={() => toggle(o.id, selectedOrderIds, setSelectedOrderIds)} />
              <span className="font-mono">{o.code || o.id.slice(0, 8)}</span>
              <span className="text-slate-400">{o.orderlines.length} items</span>
            </label>
          ))}
        </div>
        <div className="max-h-24 overflow-y-auto border border-slate-100 rounded">
          {availableVehicles.map(v => (
            <label key={v.id || v.code} className="flex items-center gap-2 px-2 py-1 text-xs border-b border-slate-50">
              <input type="checkbox" checked={!!v.id && selectedVehicleIds.includes(v.id)} onChange={() => v.id && toggle(v.id, selectedVehicleIds, setSelectedVehicleIds)} />
              <span className="font-mono">{v.code}</span>
              <span className="text-slate-400">({v.startPos.x},{v.startPos.y})</span>
            </label>
          ))}
        </div>
        <div className="flex gap-2">
          <button onClick={handleCreateWave} disabled={selectedOrderIds.length === 0 || isComputingPreview}
            className="flex items-center gap-1 text-xs bg-indigo-600 disabled:bg-slate-300 text-white px-2.5 py-1.5 rounded hover:bg-indigo-700">
            <Send size={12} /> Save Wave Draft
          </button>
          <button onClick={handleOverrideWave} disabled={!activeWave || activeWave.status !== 'DRAFT' || selectedOrderIds.length === 0 || isComputingPreview}
            className="flex items-center gap-1 text-xs bg-amber-600 disabled:bg-slate-300 text-white px-2.5 py-1.5 rounded hover:bg-amber-700">
            Override Draft
          </button>
        </div>
      </div>

      <div className="border border-slate-200 rounded-lg p-3 bg-white space-y-2">
        <h3 className="text-xs font-bold text-slate-700 flex items-center gap-1"><SlidersHorizontal size={14} /> Scheduler</h3>
        <label className="flex items-center gap-2 text-xs"><input type="checkbox" checked={policyDraft.enabled} onChange={e => setPolicyDraft(p => ({ ...p, enabled: e.target.checked }))} /> Enabled</label>
        <label className="flex items-center gap-2 text-xs"><input type="checkbox" checked={policyDraft.autoPreview} onChange={e => setPolicyDraft(p => ({ ...p, autoPreview: e.target.checked }))} /> Auto preview</label>
        <div className="grid grid-cols-2 gap-2">
          <input type="number" min={1} value={policyDraft.maxOrdersPerWave} onChange={e => setPolicyDraft(p => ({ ...p, maxOrdersPerWave: parseInt(e.target.value) || 1 }))}
            className="text-xs border border-slate-200 rounded px-2 py-1" title="Max orders" />
          <input type="number" min={1} value={policyDraft.maxVehiclesPerWave} onChange={e => setPolicyDraft(p => ({ ...p, maxVehiclesPerWave: parseInt(e.target.value) || 1 }))}
            className="text-xs border border-slate-200 rounded px-2 py-1" title="Max vehicles" />
        </div>
        <div className="flex gap-2">
          <button onClick={savePolicy} className="text-xs bg-slate-800 text-white px-2.5 py-1.5 rounded hover:bg-slate-900">Save Policy</button>
          <button onClick={runScheduler} disabled={isComputingPreview} className="text-xs bg-emerald-600 disabled:bg-slate-300 text-white px-2.5 py-1.5 rounded hover:bg-emerald-700">Run Once</button>
        </div>
      </div>

      <button
        onClick={handleComputePreview}
        disabled={!canCompute || isComputingPreview}
        className="w-full flex items-center justify-center gap-2 bg-indigo-600 hover:bg-indigo-700 disabled:bg-slate-300 text-white px-4 py-3 rounded-lg font-medium transition-colors shadow-md"
      >
        {isComputingPreview ? (
          <><Loader2 size={18} className="animate-spin" /> Computing...</>
        ) : (
          <><BarChart3 size={18} /> {activeWave?.status === 'DRAFT' ? 'Request Plan Preview' : 'Load Plan Preview'}</>
        )}
      </button>

      {!canCompute && (
        <p className="text-xs text-slate-400">Load layout and create/select a wave first.</p>
      )}

      {previewResult && (
        <div className="space-y-3">
          <h3 className="text-sm font-semibold text-slate-700">Plan Evaluation</h3>

          {recommendedPlan && (
            <div className="border border-slate-200 rounded-lg p-3 bg-white space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2 text-sm font-bold text-slate-800">
                    <Trophy size={16} className="text-amber-500" />
                    Recommended plan: {recommendedPlan.label}
                  </div>
                  <p className="text-xs text-slate-500 mt-1">
                    Ranking uses estimated picking time first, then route length, waiting, and constraint effort.
                  </p>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-2 text-xs">
                <SummaryTile label="Orders in wave" value={activeWave?.numberOfOrders ?? 0} />
                <SummaryTile label="AGVs used" value={recommendedPlan.vehicles || activeWave?.selectedVehicleCodes.length || 0} />
                <SummaryTile label="Estimated completion" value={recommendedPlan.metrics.estimatedPickingTime} unit="steps" />
                <SummaryTile label="Baseline conflicts" value={baselineConflicts} tone={baselineConflicts ? 'warn' : 'ok'} />
                <SummaryTile label="Resolved conflicts" value={recommendedPlan.metrics.conflictsResolved ?? 0} />
                <SummaryTile label="Idle steps" value={recommendedPlan.metrics.idleSteps ?? 0} />
              </div>
            </div>
          )}

          {planOptions.map((option, index) => (
            <MetricCard
              key={option.algo}
              title={option.title}
              metrics={option.metrics}
              color={option.color}
              rank={index + 1}
              recommended={option.algo === recommendedPlan?.algo}
              action={<AlgoActions onSim={() => handleStartSimulation(option.algo)} onStart={() => handleStartPicking(option.algo)} />}
            />
          ))}
        </div>
      )}
    </div>
  );
}

function AlgoActions({ onSim, onStart }: { onSim: () => void; onStart: () => void }) {
  return (
    <div className="flex gap-1">
      <button onClick={onSim}
        className="flex items-center gap-1 text-xs bg-slate-700 text-white px-2 py-1.5 rounded hover:bg-slate-800">
        <Play size={12} /> Preview 3D
      </button>
      <button onClick={onStart}
        className="flex items-center gap-1 text-xs bg-indigo-600 text-white px-2 py-1.5 rounded hover:bg-indigo-700">
        Start
      </button>
    </div>
  );
}

function MetricCard({ title, metrics, conflicts, color, action, rank, recommended }: {
  title: string;
  metrics: AlgoMetrics;
  conflicts?: number;
  color: string;
  action?: React.ReactNode;
  rank?: number;
  recommended?: boolean;
}) {
  return (
    <div className={`border rounded-lg p-3 ${color}`}>
      <div className="mb-2">
        <div className="flex items-center gap-2 flex-wrap">
          <h4 className="text-xs font-bold text-slate-700">{title}</h4>
          {rank && <span className="text-[10px] font-semibold text-slate-500">#{rank}</span>}
          {recommended && <span className="text-[10px] font-bold uppercase tracking-wide text-amber-700 bg-amber-100 border border-amber-200 rounded-full px-2 py-0.5">Recommended</span>}
        </div>
        {action && <div className="mt-2">{action}</div>}
      </div>
      <div className="grid grid-cols-2 gap-x-4 gap-y-1 text-xs">
        <MetricRow label="Est. Picking Time" value={metrics.estimatedPickingTime} unit="steps" />
        <MetricRow label="Total Path Length" value={metrics.totalPathLength} unit="cells" />
        <MetricRow label="Avg Path Length" value={Math.round(metrics.averagePathLength)} unit="cells" />
        {metrics.idleSteps !== undefined && <MetricRow label="Idle Steps" value={metrics.idleSteps} />}
        {metrics.estimatedVehiclesStoppingTime !== undefined && <MetricRow label="Stop Time" value={metrics.estimatedVehiclesStoppingTime} unit="steps" />}
        {metrics.conflictsResolved !== undefined && <MetricRow label="Resolved Conflicts" value={metrics.conflictsResolved} />}
        {metrics.totalConstraintsAdded !== undefined && <MetricRow label="Constraints Added" value={metrics.totalConstraintsAdded} />}
        {conflicts !== undefined && <MetricRow label="Conflicts Found" value={conflicts} highlight />}
      </div>
    </div>
  );
}

function SummaryTile({ label, value, unit, tone }: { label: string; value: number; unit?: string; tone?: 'ok' | 'warn' }) {
  const toneClass = tone === 'warn' ? 'text-amber-700' : tone === 'ok' ? 'text-emerald-700' : 'text-slate-800';
  return (
    <div className="rounded-md border border-slate-100 bg-slate-50 px-2 py-2">
      <div className="text-[10px] uppercase tracking-wide text-slate-400">{label}</div>
      <div className={`font-mono text-sm font-bold ${toneClass}`}>{value}{unit ? ` ${unit}` : ''}</div>
    </div>
  );
}

function MetricRow({ label, value, unit, highlight }: { label: string; value: number; unit?: string; highlight?: boolean }) {
  return (
    <div className="flex justify-between">
      <span className="text-slate-500">{label}</span>
      <span className={`font-mono font-semibold ${highlight ? 'text-red-600' : 'text-slate-800'}`}>
        {value}{unit ? ` ${unit}` : ''}
      </span>
    </div>
  );
}
