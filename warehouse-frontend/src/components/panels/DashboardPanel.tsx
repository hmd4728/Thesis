import { useMemo } from 'react';
import {
  Package, ShoppingCart, Truck, Activity, TrendingUp, Clock, AlertTriangle, CheckCircle2,
} from 'lucide-react';
import { useStore } from '../../store/useStore';

/* ------------------------------------------------------------------ */
/*  Tiny stat card                                                     */
/* ------------------------------------------------------------------ */

function StatCard({ label, value, sub, icon, color = 'indigo' }: {
  label: string; value: string | number; sub?: string;
  icon: React.ReactNode; color?: string;
}) {
  const bg = `bg-${color}-50`;
  const ring = `ring-${color}-200`;
  const iconBg = `bg-${color}-100 text-${color}-600`;
  return (
    <div className={`${bg} ring-1 ${ring} rounded-xl p-4 flex items-start gap-3`}>
      <div className={`${iconBg} rounded-lg p-2 shrink-0`}>{icon}</div>
      <div className="min-w-0">
        <p className="text-xs font-medium text-slate-500 uppercase tracking-wide">{label}</p>
        <p className="text-2xl font-bold text-slate-800 leading-tight">{value}</p>
        {sub && <p className="text-xs text-slate-400 mt-0.5 truncate">{sub}</p>}
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/*  Horizontal mini bar                                                */
/* ------------------------------------------------------------------ */

function MiniBar({ segments }: { segments: { value: number; color: string; label: string }[] }) {
  const total = segments.reduce((s, seg) => s + seg.value, 0);
  if (total === 0) return <div className="h-3 rounded-full bg-slate-100" />;
  return (
    <div className="space-y-1">
      <div className="h-3 rounded-full bg-slate-100 flex overflow-hidden">
        {segments.map((seg, i) => seg.value > 0 && (
          <div key={i} className={`${seg.color} transition-all duration-500`}
            style={{ width: `${(seg.value / total) * 100}%` }} />
        ))}
      </div>
      <div className="flex gap-3 flex-wrap">
        {segments.map((seg, i) => (
          <span key={i} className="flex items-center gap-1 text-[10px] text-slate-500">
            <span className={`w-2 h-2 rounded-full ${seg.color}`} /> {seg.label}: {seg.value}
          </span>
        ))}
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/*  Vehicle row                                                        */
/* ------------------------------------------------------------------ */

function VehicleRow({ code, status, picked, total }: {
  code: string; status: string; picked: number; total: number;
}) {
  const pct = total > 0 ? Math.round((picked / total) * 100) : 0;
  const statusColor: Record<string, string> = {
    available: 'bg-green-100 text-green-700',
    picking: 'bg-amber-100 text-amber-700',
    idle: 'bg-slate-100 text-slate-500',
    done: 'bg-blue-100 text-blue-700',
    maintenance: 'bg-red-100 text-red-700',
    offline: 'bg-slate-200 text-slate-400',
  };
  return (
    <div className="flex items-center gap-3 py-2 border-b border-slate-100 last:border-0">
      <span className="font-mono text-sm font-semibold text-slate-700 w-20">{code}</span>
      <span className={`text-[10px] font-semibold uppercase px-2 py-0.5 rounded-full ${statusColor[status] || 'bg-slate-100 text-slate-500'}`}>
        {status}
      </span>
      <div className="flex-1">
        {total > 0 && (
          <div className="flex items-center gap-2">
            <div className="flex-1 h-2 rounded-full bg-slate-100 overflow-hidden">
              <div className="h-full bg-indigo-500 rounded-full transition-all duration-300" style={{ width: `${pct}%` }} />
            </div>
            <span className="text-xs text-slate-400 w-12 text-right">{picked}/{total}</span>
          </div>
        )}
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/*  Main dashboard                                                     */
/* ------------------------------------------------------------------ */

export function DashboardPanel() {
  const orders = useStore(s => s.orders);
  const vehicles = useStore(s => s.vehicles);
  const waves = useStore(s => s.waves);
  const cartons = useStore(s => s.cartons);
  const paths = useStore(s => s.simulationPaths);
  const isLive = useStore(s => s.isLiveExecution);
  const syncedPicks = useStore(s => s.syncedPicks);
  const syncedFinishes = useStore(s => s.syncedFinishes);
  const previewResult = useStore(s => s.previewResult);

  /* ----- Order stats ----- */
  const orderStats = useMemo(() => {
    const pending = orders.filter(o => o.status === 'pending').length;
    const processing = orders.filter(o => o.status === 'processing').length;
    const fulfilled = orders.filter(o => o.status === 'fulfilled').length;
    const cancelled = orders.filter(o => o.status === 'cancelled').length;
    return { pending, processing, fulfilled, cancelled, total: orders.length };
  }, [orders]);

  /* ----- Wave stats ----- */
  const waveStats = useMemo(() => {
    const draft = waves.filter(w => w.status === 'DRAFT').length;
    const ready = waves.filter(w => w.status === 'READY').length;
    const executing = waves.filter(w => w.status === 'EXECUTING').length;
    const fulfilled = waves.filter(w => w.status === 'FULFILLED').length;
    const cancelled = waves.filter(w => w.status === 'CANCELLED').length;
    return { draft, ready, executing, fulfilled, cancelled, total: waves.length };
  }, [waves]);

  /* ----- Vehicle stats ----- */
  const vehicleStats = useMemo(() => {
    const available = vehicles.filter(v => v.status === 'available' || v.status === 'idle').length;
    const picking = vehicles.filter(v => v.status === 'picking').length;
    const other = vehicles.length - available - picking;
    return { available, picking, other, total: vehicles.length };
  }, [vehicles]);

  /* ----- Per-vehicle pick progress (from backend job data) ----- */
  const vehicleProgress = useMemo(() => {
    return vehicles.map(v => {
      const job = v.job;
      const total = job?.cartons?.length ?? 0;
      const picked = job?.cartons?.filter(c => c.isPicked).length ?? 0;
      return { code: v.code, status: v.status, picked, total };
    });
  }, [vehicles]);

  /* ----- Algorithm comparison ----- */
  const algoComparison = useMemo(() => {
    if (!previewResult) return null;
    const algos: { name: string; metrics: typeof previewResult.cooperativeAStarResult.metrics }[] = [];
    if (previewResult.cooperativeAStarResult?.metrics) {
      algos.push({ name: 'CA*', metrics: previewResult.cooperativeAStarResult.metrics });
    }
    if (previewResult.cbsResult?.metrics) {
      algos.push({ name: 'CBS', metrics: previewResult.cbsResult.metrics });
    }
    if (previewResult.eecbsResult?.metrics) {
      algos.push({ name: 'EECBS', metrics: previewResult.eecbsResult.metrics });
    }
    return algos;
  }, [previewResult]);

  /* ----- Live execution summary ----- */
  const liveStats = useMemo(() => {
    if (!isLive) return null;
    const totalCartons = paths.reduce((sum, v) => sum + v.job.cartons.length, 0);
    const totalVehicles = paths.length;
    return {
      pickedCount: syncedPicks.size,
      totalCartons,
      finishedVehicles: syncedFinishes.size,
      totalVehicles,
      completionPct: totalCartons > 0 ? Math.round((syncedPicks.size / totalCartons) * 100) : 0,
    };
  }, [isLive, paths, syncedPicks, syncedFinishes]);

  return (
    <div className="h-full overflow-y-auto bg-slate-50">
      <div className="max-w-6xl mx-auto p-6 space-y-6">
        {/* Header */}
        <div className="flex items-center gap-3">
          <Activity size={24} className="text-indigo-600" />
          <h1 className="text-xl font-bold text-slate-800">Operational Dashboard</h1>
          {isLive && (
            <span className="ml-2 px-2.5 py-1 text-xs font-bold bg-green-100 text-green-700 rounded-full animate-pulse">
              LIVE EXECUTION
            </span>
          )}
        </div>

        {/* KPI cards row */}
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <StatCard label="Total Orders" value={orderStats.total}
            sub={`${orderStats.fulfilled} fulfilled`}
            icon={<ShoppingCart size={18} />} color="indigo" />
          <StatCard label="Active Waves" value={waveStats.executing}
            sub={`${waveStats.total} total`}
            icon={<Activity size={18} />} color="amber" />
          <StatCard label="Vehicles" value={vehicleStats.total}
            sub={`${vehicleStats.picking} picking`}
            icon={<Truck size={18} />} color="emerald" />
          <StatCard label="Cartons in Warehouse" value={cartons.length}
            sub={isLive ? `${syncedPicks.size} picked this wave` : undefined}
            icon={<Package size={18} />} color="violet" />
        </div>

        {/* Live execution progress */}
        {liveStats && (
          <div className="bg-white rounded-xl ring-1 ring-slate-200 p-5 space-y-4">
            <h2 className="text-sm font-semibold text-slate-700 flex items-center gap-2">
              <TrendingUp size={16} className="text-green-600" /> Live Execution Progress
            </h2>
            <div className="grid grid-cols-3 gap-4">
              <div className="text-center">
                <p className="text-3xl font-bold text-indigo-600">{liveStats.completionPct}%</p>
                <p className="text-xs text-slate-400">Overall Completion</p>
              </div>
              <div className="text-center">
                <p className="text-3xl font-bold text-slate-800">{liveStats.pickedCount}<span className="text-lg text-slate-400">/{liveStats.totalCartons}</span></p>
                <p className="text-xs text-slate-400">Cartons Picked</p>
              </div>
              <div className="text-center">
                <p className="text-3xl font-bold text-slate-800">{liveStats.finishedVehicles}<span className="text-lg text-slate-400">/{liveStats.totalVehicles}</span></p>
                <p className="text-xs text-slate-400">Vehicles Finished</p>
              </div>
            </div>
            <div className="h-4 rounded-full bg-slate-100 overflow-hidden">
              <div className="h-full bg-gradient-to-r from-indigo-500 to-emerald-500 rounded-full transition-all duration-500"
                style={{ width: `${liveStats.completionPct}%` }} />
            </div>
          </div>
        )}

        {/* Order breakdown */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="bg-white rounded-xl ring-1 ring-slate-200 p-5 space-y-3">
            <h2 className="text-sm font-semibold text-slate-700 flex items-center gap-2">
              <ShoppingCart size={16} /> Order Status
            </h2>
            <MiniBar segments={[
              { value: orderStats.pending, color: 'bg-amber-400', label: 'Pending' },
              { value: orderStats.processing, color: 'bg-blue-400', label: 'Processing' },
              { value: orderStats.fulfilled, color: 'bg-green-400', label: 'Fulfilled' },
              { value: orderStats.cancelled, color: 'bg-red-400', label: 'Cancelled' },
            ]} />
          </div>

          <div className="bg-white rounded-xl ring-1 ring-slate-200 p-5 space-y-3">
            <h2 className="text-sm font-semibold text-slate-700 flex items-center gap-2">
              <Activity size={16} /> Wave Status
            </h2>
            <MiniBar segments={[
              { value: waveStats.draft, color: 'bg-slate-400', label: 'Draft' },
              { value: waveStats.ready, color: 'bg-amber-400', label: 'Ready' },
              { value: waveStats.executing, color: 'bg-blue-400', label: 'Executing' },
              { value: waveStats.fulfilled, color: 'bg-green-400', label: 'Fulfilled' },
              { value: waveStats.cancelled, color: 'bg-red-400', label: 'Cancelled' },
            ]} />
          </div>
        </div>

        {/* Vehicle progress table */}
        <div className="bg-white rounded-xl ring-1 ring-slate-200 p-5 space-y-3">
          <h2 className="text-sm font-semibold text-slate-700 flex items-center gap-2">
            <Truck size={16} /> Vehicle Status & Pick Progress
          </h2>
          {vehicleProgress.length === 0 ? (
            <p className="text-sm text-slate-400">No vehicles loaded.</p>
          ) : (
            <div className="divide-y divide-slate-100">
              {vehicleProgress.map(v => (
                <VehicleRow key={v.code} {...v} />
              ))}
            </div>
          )}
        </div>

        {/* Algorithm comparison */}
        {algoComparison && algoComparison.length > 0 && (
          <div className="bg-white rounded-xl ring-1 ring-slate-200 p-5 space-y-3">
            <h2 className="text-sm font-semibold text-slate-700 flex items-center gap-2">
              <Clock size={16} /> Algorithm Comparison (Latest Preview)
            </h2>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-xs text-slate-400 uppercase tracking-wide border-b border-slate-100">
                    <th className="text-left py-2 pr-4">Metric</th>
                    {algoComparison.map(a => (
                      <th key={a.name} className="text-right py-2 px-3">{a.name}</th>
                    ))}
                  </tr>
                </thead>
                <tbody className="text-slate-700">
                  <tr className="border-b border-slate-50">
                    <td className="py-2 pr-4 text-slate-500">Est. Picking Time</td>
                    {algoComparison.map(a => (
                      <td key={a.name} className="text-right py-2 px-3 font-mono">{a.metrics.estimatedPickingTime} steps</td>
                    ))}
                  </tr>
                  <tr className="border-b border-slate-50">
                    <td className="py-2 pr-4 text-slate-500">Total Path Length</td>
                    {algoComparison.map(a => (
                      <td key={a.name} className="text-right py-2 px-3 font-mono">{a.metrics.totalPathLength} cells</td>
                    ))}
                  </tr>
                  <tr className="border-b border-slate-50">
                    <td className="py-2 pr-4 text-slate-500">Avg Path Length</td>
                    {algoComparison.map(a => (
                      <td key={a.name} className="text-right py-2 px-3 font-mono">{a.metrics.averagePathLength} cells</td>
                    ))}
                  </tr>
                  <tr className="border-b border-slate-50">
                    <td className="py-2 pr-4 text-slate-500">Idle Steps</td>
                    {algoComparison.map(a => (
                      <td key={a.name} className="text-right py-2 px-3 font-mono">{a.metrics.idleSteps ?? '-'}</td>
                    ))}
                  </tr>
                  <tr className="border-b border-slate-50">
                    <td className="py-2 pr-4 text-slate-500">Conflicts Resolved</td>
                    {algoComparison.map(a => {
                      const v = a.metrics.conflictsResolved;
                      return (
                        <td key={a.name} className="text-right py-2 px-3 font-mono">
                          {v != null && v > 0 ? (
                            <span className="inline-flex items-center gap-1">
                              <AlertTriangle size={12} className="text-amber-500" /> {v}
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1">
                              <CheckCircle2 size={12} className="text-green-500" /> 0
                            </span>
                          )}
                        </td>
                      );
                    })}
                  </tr>
                  <tr>
                    <td className="py-2 pr-4 text-slate-500">Stop Time</td>
                    {algoComparison.map(a => (
                      <td key={a.name} className="text-right py-2 px-3 font-mono">{a.metrics.estimatedVehiclesStoppingTime ?? '-'} steps</td>
                    ))}
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
