import { useCallback, useEffect, useMemo, useState } from 'react';
import { CheckCircle, ChevronDown, ChevronUp, RefreshCw, Save, Upload, Warehouse, Wand2 } from 'lucide-react';
import { api } from '../../api/client';
import { useStore } from '../../store/useStore';
import type { LayoutConfig } from '../../utils/layoutGenerator';
import { DEFAULT_LAYOUT_CONFIG, generateLayoutFromConfig } from '../../utils/layoutGenerator';
import { parseLayoutMatrix } from '../../utils/parsers';
import { inferBlocksFromMatrix } from '../../utils/coordinates';
import { errorText, toast } from '../../utils/toast';
import type { LayoutSummary } from '../../types';

function ConfigField({ label, value, onChange, min = 1 }: { label: string; value: number; onChange: (v: number) => void; min?: number }) {
  return (
    <div className="flex items-center justify-between gap-2">
      <label className="shrink-0 text-xs text-slate-600">{label}</label>
      <input
        type="number"
        min={min}
        value={value}
        onChange={e => onChange(Math.max(min, parseInt(e.target.value) || min))}
        className="w-20 rounded border border-slate-200 px-2 py-1 text-right text-xs focus:outline-none focus:ring-1 focus:ring-indigo-400"
      />
    </div>
  );
}

function fileBaseName(filename: string): string {
  const dot = filename.lastIndexOf('.');
  return dot > 0 ? filename.slice(0, dot) : filename;
}

export function WarehousePanel() {
  const {
    layout, blocks, setLayout, setBlocks, setProducts, setCartons, setOrders, setVehicles, setWaves, setSimulationPaths,
    setTotalSteps, setCurrentStep, setApiStatus,
  } = useStore();
  const [layouts, setLayouts] = useState<LayoutSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [showConfig, setShowConfig] = useState(false);
  const [config, setConfig] = useState<LayoutConfig>(DEFAULT_LAYOUT_CONFIG);
  const [draftName, setDraftName] = useState('');

  const normalizedDraftName = draftName.trim().toLowerCase();
  const duplicateName = useMemo(
    () => !!normalizedDraftName && layouts.some(l => l.name.trim().toLowerCase() === normalizedDraftName),
    [layouts, normalizedDraftName],
  );
  const isDraft = !!layout && !layout.id;
  const canSave = isDraft && !!draftName.trim() && !duplicateName && !saving;

  const clearLayoutRuntime = useCallback(() => {
    setProducts([]);
    setCartons([]);
    setOrders([]);
    setVehicles([]);
    setWaves([]);
    setSimulationPaths([]);
    setTotalSteps(0);
    setCurrentStep(0);
  }, [setCartons, setCurrentStep, setOrders, setProducts, setSimulationPaths, setTotalSteps, setVehicles, setWaves]);

  const refreshLayouts = useCallback(async () => {
    setLoading(true);
    try {
      const next = await api.layouts();
      setLayouts(next);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(`Layout list failed: ${message}`);
    } finally {
      setLoading(false);
    }
  }, [setApiStatus]);

  useEffect(() => {
    void refreshLayouts();
  }, [refreshLayouts]);

  useEffect(() => {
    setDraftName(layout?.name || '');
  }, [layout?.id, layout?.name]);

  const selectLayout = useCallback(async (id: string) => {
    setLoading(true);
    try {
      const record = await api.layout(id);
      const layoutId = record.layout.id;
      if (!layoutId) throw new Error('Selected layout response has no id.');
      setLayout(record.layout);
      setBlocks(record.blocks);
      const [productData, scopedCartons, orderData, scopedVehicles, waveData] = await Promise.all([
        api.products(),
        api.cartons(layoutId),
        api.orders(),
        api.vehicles(layoutId),
        api.waves(),
      ]);
      setProducts(productData.filter(p => !p.layoutId || p.layoutId === layoutId));
      setCartons(scopedCartons);
      setOrders(orderData.filter(o => !o.layoutId || o.layoutId === layoutId));
      setVehicles(scopedVehicles);
      setWaves(waveData);
      setSimulationPaths([]);
      setTotalSteps(0);
      setCurrentStep(0);
      setApiStatus('connected');
      toast.success(`Selected layout ${record.layout.name || id}.`);
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(`Layout selection failed: ${message}`);
    } finally {
      setLoading(false);
    }
  }, [setApiStatus, setBlocks, setCartons, setCurrentStep, setLayout, setOrders, setProducts, setSimulationPaths, setTotalSteps, setVehicles, setWaves]);

  const updateConfig = (key: keyof LayoutConfig, value: number) => {
    setConfig(prev => ({ ...prev, [key]: value }));
  };

  const handleGenerateDraft = useCallback(() => {
    try {
      const generated = generateLayoutFromConfig(config);
      const name = draftName.trim() || 'Generated Layout';
      setLayout({ ...generated.layout, id: undefined, active: false, name });
      setBlocks(generated.blocks);
      clearLayoutRuntime();
      toast.info('Draft layout rendered. Save creates a new layout.');
    } catch (err) {
      toast.error(`Error generating layout: ${errorText(err)}`);
    }
  }, [clearLayoutRuntime, config, draftName, setBlocks, setLayout]);

  const handleUploadDraft = useCallback(async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    try {
      const text = await file.text();
      const parsed = parseLayoutMatrix(text);
      const name = fileBaseName(file.name);
      setLayout({ ...parsed, id: undefined, active: false, name });
      setBlocks(inferBlocksFromMatrix(parsed.matrix));
      setDraftName(name);
      clearLayoutRuntime();
      toast.info('Layout upload rendered as draft. Save creates a new layout.');
    } catch (err) {
      toast.error(`Error parsing layout file: ${errorText(err)}`);
    }
  }, [clearLayoutRuntime, setBlocks, setLayout]);

  const handleSaveDraft = useCallback(async () => {
    const name = draftName.trim();
    if (!layout) {
      toast.error('No layout draft to save.');
      return;
    }
    if (layout.id) {
      toast.info('Selected saved layouts are read-only here. Generate or upload a draft first.');
      return;
    }
    if (!name) {
      toast.error('Layout name is required.');
      return;
    }
    if (duplicateName) {
      toast.error('Layout name already exists.');
      return;
    }

    setSaving(true);
    try {
      const record = await api.createLayoutRecord({ ...layout, name }, blocks, name);
      const layoutId = record.layout.id;
      if (!layoutId) throw new Error('Created layout response has no id.');
      setLayout(record.layout);
      setBlocks(record.blocks);
      setLayouts(await api.layouts());
      const [productData, scopedCartons, orderData, scopedVehicles, waveData] = await Promise.all([
        api.products(),
        api.cartons(layoutId),
        api.orders(),
        api.vehicles(layoutId),
        api.waves(),
      ]);
      setProducts(productData.filter(p => !p.layoutId || p.layoutId === layoutId));
      setCartons(scopedCartons);
      setOrders(orderData.filter(o => !o.layoutId || o.layoutId === layoutId));
      setVehicles(scopedVehicles);
      setWaves(waveData);
      setApiStatus('connected');
      toast.success(`Created layout ${record.layout.name || name}.`);
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(`Layout save failed: ${message}`);
    } finally {
      setSaving(false);
    }
  }, [blocks, draftName, duplicateName, layout, setApiStatus, setBlocks, setCartons, setLayout, setOrders, setProducts, setVehicles, setWaves]);

  return (
    <div className="h-full overflow-y-auto p-4 space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="flex items-center gap-2 text-lg font-bold text-slate-800">
          <Warehouse size={20} /> Warehouse
        </h2>
        <button
          onClick={refreshLayouts}
          disabled={loading}
          className="rounded p-1.5 text-slate-500 hover:bg-slate-100 disabled:text-slate-300"
          title="Refresh layouts"
        >
          <RefreshCw size={16} className={loading ? 'animate-spin' : ''} />
        </button>
      </div>

      <div className="rounded-lg border border-slate-200 bg-white p-3 space-y-2">
        <div className="flex items-center justify-between">
          <h3 className="text-xs font-bold uppercase tracking-wide text-slate-500">Saved Layouts</h3>
          <span className="text-[10px] text-slate-400">{layouts.length} total</span>
        </div>
        <div className="max-h-48 space-y-2 overflow-y-auto">
          {layouts.length === 0 ? (
            <p className="text-xs text-slate-400">No layouts saved.</p>
          ) : layouts.map(item => (
            <button
              key={item.id}
              type="button"
              onClick={() => selectLayout(item.id)}
              className={`w-full rounded-lg border px-3 py-2 text-left transition-colors ${
                layout?.id === item.id
                  ? 'border-indigo-300 bg-indigo-50'
                  : 'border-slate-200 bg-white hover:border-slate-300 hover:bg-slate-50'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="truncate text-sm font-semibold text-slate-800">{item.name || item.id}</span>
              </div>
              <div className="mt-1 text-[10px] text-slate-400">
                Depot {item.vehicleAreaWidth}x{item.vehicleAreaHeight}
              </div>
            </button>
          ))}
        </div>
      </div>

      <div className="rounded-lg border border-slate-200 bg-white p-3 space-y-3">
        <div>
          <h3 className="text-xs font-bold uppercase tracking-wide text-slate-500">Draft Layout</h3>
          <p className="mt-1 text-xs text-slate-400">Upload or generate renders locally; save creates a new layout.</p>
        </div>

        <div>
          <label className="mb-1 block text-xs font-medium text-slate-600">Layout Name</label>
          <input
            value={draftName}
            onChange={e => setDraftName(e.target.value)}
            placeholder="Unique layout name"
            className="w-full rounded border border-slate-200 px-2 py-1.5 text-sm focus:outline-none focus:ring-1 focus:ring-indigo-400"
          />
          {duplicateName && isDraft && <p className="mt-1 text-[10px] text-red-600">Name already exists.</p>}
        </div>

        <label className="flex cursor-pointer items-center justify-center gap-2 rounded-lg border border-dashed border-indigo-200 bg-indigo-50 px-3 py-2 text-sm font-medium text-indigo-700 hover:bg-indigo-100">
          <Upload size={14} />
          Upload Draft .txt
          <input type="file" accept=".txt" className="hidden" onChange={handleUploadDraft} />
        </label>

        <div className="overflow-hidden rounded-lg border border-slate-200">
          <button
            type="button"
            onClick={() => setShowConfig(!showConfig)}
            className="flex w-full items-center justify-between px-3 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            <span className="flex items-center gap-2"><Wand2 size={14} /> Manual Generator</span>
            {showConfig ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
          </button>
          {showConfig && (
            <div className="space-y-3 border-t border-slate-100 px-3 pb-3 pt-3">
              <p className="text-[10px] font-semibold uppercase tracking-wide text-slate-400">Grid</p>
              <ConfigField label="Columns" value={config.gridCols} onChange={v => updateConfig('gridCols', v)} />
              <ConfigField label="Rows" value={config.gridRows} onChange={v => updateConfig('gridRows', v)} />

              <p className="pt-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">Blocks</p>
              <ConfigField label="Block Rows" value={config.blockRows} onChange={v => updateConfig('blockRows', v)} />
              <ConfigField label="Block Columns" value={config.blockCols} onChange={v => updateConfig('blockCols', v)} />
              <ConfigField label="Shelves / Block" value={config.shelvesPerBlock} onChange={v => updateConfig('shelvesPerBlock', v)} min={2} />
              <ConfigField label="Cells / Shelf" value={config.cellsPerShelf} onChange={v => updateConfig('cellsPerShelf', v)} />
              <ConfigField label="Aisle Width" value={config.aisleWidth} onChange={v => updateConfig('aisleWidth', v)} />

              <p className="pt-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">Depot</p>
              <div className="grid grid-cols-2 gap-2">
                <ConfigField label="X" value={config.startX} onChange={v => updateConfig('startX', v)} min={0} />
                <ConfigField label="Y" value={config.startY} onChange={v => updateConfig('startY', v)} min={0} />
                <ConfigField label="Width" value={config.startWidth} onChange={v => updateConfig('startWidth', v)} />
                <ConfigField label="Height" value={config.startHeight} onChange={v => updateConfig('startHeight', v)} />
              </div>

              <p className="pt-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">Drop Zone</p>
              <div className="grid grid-cols-2 gap-2">
                <ConfigField label="X" value={config.dropX} onChange={v => updateConfig('dropX', v)} min={0} />
                <ConfigField label="Y" value={config.dropY} onChange={v => updateConfig('dropY', v)} min={0} />
                <ConfigField label="Width" value={config.dropWidth} onChange={v => updateConfig('dropWidth', v)} />
                <ConfigField label="Height" value={config.dropHeight} onChange={v => updateConfig('dropHeight', v)} />
              </div>

              <button
                onClick={handleGenerateDraft}
                className="flex w-full items-center justify-center gap-2 rounded-lg bg-emerald-600 px-3 py-2 text-sm font-medium text-white transition-colors hover:bg-emerald-700"
              >
                <Wand2 size={14} />
                Generate Draft
              </button>
            </div>
          )}
        </div>

        <button
          onClick={handleSaveDraft}
          disabled={!canSave}
          className="flex w-full items-center justify-center gap-2 rounded-lg bg-slate-800 px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-slate-900 disabled:bg-slate-300"
        >
          {layout?.id ? <CheckCircle size={16} /> : <Save size={16} />}
          {saving ? 'Saving...' : layout?.id ? 'Saved Layout Selected' : 'Save New Layout'}
        </button>
      </div>

      {layout && (
        <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs text-slate-500">
          <div className="font-semibold text-slate-700">{layout.name || 'Untitled layout'}</div>
          <div>{layout.matrix[0]?.length || 0}x{layout.matrix.length} grid</div>
          <div>{blocks.length} blocks</div>
          {!layout.id && <div className="mt-1 font-medium text-amber-600">Draft not saved</div>}
        </div>
      )}
    </div>
  );
}
