import type { Product } from '../../../types';

interface ProductStats {
  cartonCount: number;
  totalQty: number;
  layouts: Set<string>;
}

interface Props {
  products: Product[];
  stats: Map<string, ProductStats>;
  selectedSku: string | null;
  onSelect: (sku: string) => void;
  searchQuery: string;
  onSearchChange: (q: string) => void;
}

export function ProductTable({ products, stats, selectedSku, onSelect, searchQuery, onSearchChange }: Props) {
  return (
    <div className="flex flex-col h-full">
      <div className="px-4 py-3 border-b border-slate-200">
        <input
          type="text"
          placeholder="Search by name or SKU..."
          value={searchQuery}
          onChange={e => onSearchChange(e.target.value)}
          className="w-full px-3 py-1.5 text-sm border border-slate-300 rounded-md focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-transparent"
        />
      </div>
      <div className="flex-1 overflow-y-auto">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 sticky top-0">
            <tr className="text-left text-xs text-slate-500 uppercase tracking-wider">
              <th className="px-4 py-2 font-medium">Product</th>
              <th className="px-4 py-2 font-medium text-right">Qty</th>
              <th className="px-4 py-2 font-medium text-right">Cartons</th>
              <th className="px-4 py-2 font-medium text-right">Layouts</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {products.length === 0 && (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-center text-slate-400">
                  {searchQuery ? 'No products match your search' : 'No products found'}
                </td>
              </tr>
            )}
            {products.map(p => {
              const s = stats.get(p.sku);
              const isSelected = selectedSku === p.sku;
              return (
                <tr
                  key={p.id}
                  onClick={() => onSelect(p.sku)}
                  className={`cursor-pointer transition-colors ${
                    isSelected
                      ? 'bg-indigo-50 border-l-2 border-l-indigo-500'
                      : 'hover:bg-slate-50'
                  }`}
                >
                  <td className="px-4 py-2.5">
                    <div className="font-medium text-slate-800">{p.name}</div>
                    <div className="text-xs text-slate-400 font-mono">{p.sku}</div>
                  </td>
                  <td className="px-4 py-2.5 text-right tabular-nums text-slate-600">
                    {p.quantity.toLocaleString()}
                  </td>
                  <td className="px-4 py-2.5 text-right tabular-nums text-slate-600">
                    {s?.cartonCount ?? 0}
                  </td>
                  <td className="px-4 py-2.5 text-right tabular-nums text-slate-600">
                    {s?.layouts.size ?? 0}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <div className="px-4 py-2 border-t border-slate-200 text-xs text-slate-400">
        {products.length} product{products.length !== 1 ? 's' : ''}
      </div>
    </div>
  );
}
