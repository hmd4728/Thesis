import { useState } from 'react';
import { Plus, Pencil, Trash2, Check, X } from 'lucide-react';
import { api } from '../../../api/client';
import { computeCartonCoordinate } from '../../../utils/coordinates';
import { errorText, toast } from '../../../utils/toast';
import type { Carton, BlockData } from '../../../types';

interface Props {
  cartons: Carton[];
  blocks: BlockData[];
  layoutId: string;
  skuFilter: string | null;
  onCartonsChange: (cartons: Carton[]) => void;
}

const EMPTY_FORM = { sku: '', quantity: 1, blockOrder: 1, shelfOrder: 1, cellOrder: 1, cellLevel: 0 };

export function CartonTable({ cartons, blocks, layoutId, skuFilter, onCartonsChange }: Props) {
  const [showAdd, setShowAdd] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [busy, setBusy] = useState(false);

  const displayed = skuFilter ? cartons.filter(c => c.sku === skuFilter) : cartons;

  const handleAdd = async () => {
    if (!form.sku) return;
    setBusy(true);
    try {
      const coord = computeCartonCoordinate(form, blocks);
      const created = await api.createCarton({
        ...form,
        coordinate: coord,
        layoutId,
      });
      onCartonsChange([created, ...cartons]);
      setForm(EMPTY_FORM);
      setShowAdd(false);
      toast.success('Carton created.');
    } catch (err) {
      toast.error(`Error creating carton: ${errorText(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const handleEdit = async () => {
    if (!editingId) return;
    setBusy(true);
    try {
      const coord = computeCartonCoordinate(form, blocks);
      const updated = await api.updateCarton(editingId, {
        ...form,
        coordinate: coord,
        layoutId,
      });
      onCartonsChange(cartons.map(c => c.id === editingId ? updated : c));
      setEditingId(null);
      toast.success('Carton updated.');
    } catch (err) {
      toast.error(`Error updating carton: ${errorText(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (id: string) => {
    setBusy(true);
    try {
      await api.deleteCarton(id);
      onCartonsChange(cartons.filter(c => c.id !== id));
      toast.success('Carton deleted.');
    } catch (err) {
      toast.error(`Error deleting carton: ${errorText(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const startEdit = (c: Carton) => {
    setEditingId(c.id);
    setForm({
      sku: c.sku,
      quantity: c.quantity,
      blockOrder: c.blockOrder,
      shelfOrder: c.shelfOrder,
      cellOrder: c.cellOrder,
      cellLevel: c.cellLevel,
    });
  };

  const numInput = (field: keyof typeof form, value: number) => (
    <input
      type="number"
      min={0}
      value={value}
      onChange={e => setForm(f => ({ ...f, [field]: parseInt(e.target.value) || 0 }))}
      className="w-14 text-xs border border-slate-300 rounded px-1.5 py-1 text-right focus:outline-none focus:ring-1 focus:ring-indigo-400"
      disabled={busy}
    />
  );

  return (
    <div className="flex flex-col h-full">
      <div className="px-4 py-2.5 border-b border-slate-200 flex items-center justify-between">
        <span className="text-xs text-slate-500">
          {displayed.length} carton{displayed.length !== 1 ? 's' : ''}
          {skuFilter && <span className="ml-1 text-slate-400">for {skuFilter}</span>}
        </span>
        <button
          onClick={() => { setShowAdd(!showAdd); setEditingId(null); setForm({ ...EMPTY_FORM, sku: skuFilter || '' }); }}
          className="text-xs px-2.5 py-1 bg-indigo-500 text-white rounded-md hover:bg-indigo-600 flex items-center gap-1 transition-colors"
          disabled={busy}
        >
          <Plus size={12} /> Add
        </button>
      </div>

      {showAdd && (
        <div className="px-4 py-2.5 border-b border-slate-200 bg-indigo-50/50 flex flex-wrap gap-2 items-end">
          <div>
            <label className="text-[10px] text-slate-500 block">SKU</label>
            <input
              type="text"
              value={form.sku}
              onChange={e => setForm(f => ({ ...f, sku: e.target.value }))}
              className="w-24 text-xs border border-slate-300 rounded px-1.5 py-1 focus:outline-none focus:ring-1 focus:ring-indigo-400"
              disabled={busy}
            />
          </div>
          <div><label className="text-[10px] text-slate-500 block">Qty</label>{numInput('quantity', form.quantity)}</div>
          <div><label className="text-[10px] text-slate-500 block">Block</label>{numInput('blockOrder', form.blockOrder)}</div>
          <div><label className="text-[10px] text-slate-500 block">Shelf</label>{numInput('shelfOrder', form.shelfOrder)}</div>
          <div><label className="text-[10px] text-slate-500 block">Cell</label>{numInput('cellOrder', form.cellOrder)}</div>
          <div><label className="text-[10px] text-slate-500 block">Level</label>{numInput('cellLevel', form.cellLevel)}</div>
          <div className="flex gap-1">
            <button onClick={handleAdd} disabled={busy || !form.sku} className="p-1 text-green-600 hover:bg-green-50 rounded disabled:opacity-40">
              <Check size={16} />
            </button>
            <button onClick={() => setShowAdd(false)} className="p-1 text-slate-400 hover:bg-slate-100 rounded">
              <X size={16} />
            </button>
          </div>
        </div>
      )}

      <div className="flex-1 overflow-y-auto">
        <table className="w-full text-xs">
          <thead className="bg-slate-50 sticky top-0">
            <tr className="text-left text-[10px] text-slate-500 uppercase tracking-wider">
              <th className="px-3 py-1.5 font-medium">SKU</th>
              <th className="px-3 py-1.5 font-medium text-right">Qty</th>
              <th className="px-3 py-1.5 font-medium text-right">Block</th>
              <th className="px-3 py-1.5 font-medium text-right">Shelf</th>
              <th className="px-3 py-1.5 font-medium text-right">Cell</th>
              <th className="px-3 py-1.5 font-medium text-right">Level</th>
              <th className="px-3 py-1.5 font-medium text-right">Pos</th>
              <th className="px-3 py-1.5 font-medium w-16"></th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {displayed.length === 0 && (
              <tr><td colSpan={8} className="px-3 py-6 text-center text-slate-400">No cartons</td></tr>
            )}
            {displayed.map(c => (
              <tr key={c.id} className="hover:bg-slate-50">
                {editingId === c.id ? (
                  <>
                    <td className="px-3 py-1.5">
                      <input type="text" value={form.sku} onChange={e => setForm(f => ({ ...f, sku: e.target.value }))}
                        className="w-20 text-xs border border-slate-300 rounded px-1 py-0.5" disabled={busy} />
                    </td>
                    <td className="px-3 py-1.5 text-right">{numInput('quantity', form.quantity)}</td>
                    <td className="px-3 py-1.5 text-right">{numInput('blockOrder', form.blockOrder)}</td>
                    <td className="px-3 py-1.5 text-right">{numInput('shelfOrder', form.shelfOrder)}</td>
                    <td className="px-3 py-1.5 text-right">{numInput('cellOrder', form.cellOrder)}</td>
                    <td className="px-3 py-1.5 text-right">{numInput('cellLevel', form.cellLevel)}</td>
                    <td className="px-3 py-1.5 text-right text-slate-400">-</td>
                    <td className="px-3 py-1.5 text-right">
                      <div className="flex gap-0.5 justify-end">
                        <button onClick={handleEdit} disabled={busy} className="p-0.5 text-green-600 hover:bg-green-50 rounded"><Check size={14} /></button>
                        <button onClick={() => setEditingId(null)} className="p-0.5 text-slate-400 hover:bg-slate-100 rounded"><X size={14} /></button>
                      </div>
                    </td>
                  </>
                ) : (
                  <>
                    <td className="px-3 py-1.5 font-mono text-slate-700">{c.sku}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums">{c.quantity}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums">{c.blockOrder}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums">{c.shelfOrder}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums">{c.cellOrder}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums">{c.cellLevel}</td>
                    <td className="px-3 py-1.5 text-right tabular-nums text-slate-400">
                      {c.coordinate.x},{c.coordinate.y},{c.coordinate.z}
                    </td>
                    <td className="px-3 py-1.5 text-right">
                      <div className="flex gap-0.5 justify-end">
                        <button onClick={() => startEdit(c)} className="p-0.5 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded"><Pencil size={13} /></button>
                        <button onClick={() => handleDelete(c.id)} className="p-0.5 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded"><Trash2 size={13} /></button>
                      </div>
                    </td>
                  </>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
