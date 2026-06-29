import { useState } from 'react';
import { useStore } from '../../store/useStore';
import { ShoppingCart, ChevronRight, Plus, Trash2, Upload } from 'lucide-react';
import { api } from '../../api/client';
import { errorText, toast } from '../../utils/toast';
import { parseOrders } from '../../utils/parsers';

export function OrdersPanel() {
  const { orders, layout, setOrders, setApiStatus } = useStore();
  const [selectedOrder, setSelectedOrder] = useState<string | null>(null);
  const [showAdd, setShowAdd] = useState(false);
  const [sku, setSku] = useState('');
  const [quantity, setQuantity] = useState(1);
  const [busy, setBusy] = useState(false);

  const selected = orders.find(o => o.id === selectedOrder);

  const refresh = async () => {
    setOrders(await api.orders());
  };

  const handleCreate = async () => {
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    if (!sku) return;
    setBusy(true);
    try {
      const created = await api.createOrder([{ sku, quantity }], layout.id);
      setOrders([created, ...orders]);
      setSku('');
      setQuantity(1);
      setShowAdd(false);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (id: string) => {
    if (!confirm('Delete this order?')) return;
    setBusy(true);
    try {
      await api.deleteOrder(id);
      await refresh();
      setSelectedOrder(null);
      setApiStatus('connected');
    } catch (err) {
      const message = errorText(err);
      setApiStatus('error', message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  const handleUploadOrders = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    setBusy(true);
    try {
      const text = await file.text();
      const parsed = parseOrders(text);
      const imported = await api.importOrders(parsed, layout.id);
      setOrders(imported);
      toast.success('Orders imported.');
    } catch (err) {
      toast.error(`Error importing orders: ${errorText(err)}`);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="p-4 space-y-4 overflow-y-auto h-full">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-bold text-slate-800 flex items-center gap-2">
          <ShoppingCart size={20} /> Orders
        </h2>
        <div className="flex items-center gap-2">
          <label className="text-xs px-3 py-1.5 bg-slate-100 hover:bg-slate-200 rounded-md cursor-pointer flex items-center gap-1.5 transition-colors">
            <Upload size={14} /> Import JSON
            <input type="file" accept=".json" className="hidden" onChange={handleUploadOrders} />
          </label>
          <button onClick={() => setShowAdd(!showAdd)} disabled={busy}
            className="flex items-center gap-1 text-xs bg-indigo-600 disabled:bg-slate-300 text-white px-2.5 py-1.5 rounded-lg hover:bg-indigo-700">
            <Plus size={12} /> Add
          </button>
        </div>
      </div>

      {showAdd && (
        <div className="border border-indigo-200 rounded-lg p-3 bg-indigo-50 space-y-2">
          <p className="text-xs font-semibold text-indigo-700">New Order</p>
          <input placeholder="SKU" value={sku} onChange={e => setSku(e.target.value)}
            className="w-full text-xs border border-slate-200 rounded px-2 py-1.5 focus:outline-none focus:ring-1 focus:ring-indigo-400 font-mono" />
          <input type="number" min={1} value={quantity} onChange={e => setQuantity(parseInt(e.target.value) || 1)}
            className="w-full text-xs border border-slate-200 rounded px-2 py-1.5 focus:outline-none focus:ring-1 focus:ring-indigo-400" />
          <button onClick={handleCreate} disabled={busy}
            className="flex items-center gap-1 text-xs bg-indigo-600 disabled:bg-slate-300 text-white px-3 py-1.5 rounded hover:bg-indigo-700">
            <Plus size={12} /> Create
          </button>
        </div>
      )}

      {orders.length === 0 ? (
        <p className="text-sm text-slate-400">No orders loaded.</p>
      ) : (
        <>
          <div className="border border-slate-200 rounded-lg overflow-hidden">
            <table className="w-full text-xs">
              <thead className="bg-slate-50">
                <tr>
                  <th className="text-left px-3 py-2 text-slate-600 font-semibold">Order ID</th>
                  <th className="text-left px-3 py-2 text-slate-600 font-semibold">Status</th>
                  <th className="text-right px-3 py-2 text-slate-600 font-semibold">Items</th>
                  <th className="px-3 py-2"></th>
                </tr>
              </thead>
              <tbody>
                {orders.map(o => (
                  <tr key={o.id}
                      className={`border-t border-slate-100 hover:bg-slate-50 cursor-pointer ${selectedOrder === o.id ? 'bg-indigo-50' : ''}`}
                      onClick={() => setSelectedOrder(selectedOrder === o.id ? null : o.id)}>
                    <td className="px-3 py-2 font-mono text-slate-700">{o.code || o.id.slice(0, 8)}</td>
                    <td className="px-3 py-2">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                        o.status === 'pending' ? 'bg-yellow-100 text-yellow-700' :
                        o.status === 'processing' ? 'bg-blue-100 text-blue-700' :
                        'bg-green-100 text-green-700'
                      }`}>
                        {o.status.toUpperCase()}
                      </span>
                    </td>
                    <td className="px-3 py-2 text-right text-slate-600">{o.orderlines.length}</td>
                    <td className="px-3 py-2">
                      <div className="flex items-center justify-end gap-1">
                        <button onClick={(e) => { e.stopPropagation(); handleDelete(o.id); }} className="p-1 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded"><Trash2 size={12} /></button>
                        <ChevronRight size={14} className="text-slate-400" />
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {selected && (
            <div className="border border-slate-200 rounded-lg p-3 bg-white">
              <h3 className="text-sm font-semibold text-slate-700 mb-2">
                Order {selected.id} - Details
              </h3>
              <p className="text-xs text-slate-400 mb-2">
                Arrival: {new Date(selected.arrivalTime).toLocaleString()}
              </p>
              <div className="border border-slate-100 rounded overflow-hidden">
                <table className="w-full text-xs">
                  <thead className="bg-slate-50">
                    <tr>
                      <th className="text-left px-3 py-1.5 text-slate-600">SKU</th>
                      <th className="text-right px-3 py-1.5 text-slate-600">Quantity</th>
                    </tr>
                  </thead>
                  <tbody>
                    {selected.orderlines.map((ol, i) => (
                      <tr key={i} className="border-t border-slate-100">
                        <td className="px-3 py-1.5 font-mono text-slate-600">{ol.sku}</td>
                        <td className="px-3 py-1.5 text-right text-slate-700">{ol.quantity}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
