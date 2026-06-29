import type { Carton } from '../../../types';

interface ProductStats {
  cartonCount: number;
  totalQty: number;
  layouts: Set<string>;
}

interface Props {
  sku: string;
  productName: string;
  cartons: Carton[];
  stats: ProductStats | undefined;
  layoutNames: Map<string, string>;
}

export function ProductSummary({ sku, productName, cartons, stats, layoutNames }: Props) {
  const cartonCount = stats?.cartonCount ?? cartons.length;
  const totalQty = stats?.totalQty ?? cartons.reduce((sum, c) => sum + c.quantity, 0);
  const layoutCount = stats?.layouts.size ?? new Set(cartons.map(c => c.layoutId).filter(Boolean)).size;

  const layoutBreakdown = new Map<string, number>();
  for (const c of cartons) {
    if (c.layoutId) {
      layoutBreakdown.set(c.layoutId, (layoutBreakdown.get(c.layoutId) ?? 0) + 1);
    }
  }

  return (
    <div className="px-4 py-3 border-b border-slate-200 bg-white">
      <div className="flex items-baseline gap-2 mb-3">
        <h3 className="text-sm font-semibold text-slate-800">{productName}</h3>
        <span className="text-xs text-slate-400 font-mono">{sku}</span>
      </div>
      <div className="flex gap-4 mb-3">
        <StatCard label="Total Quantity" value={totalQty} />
        <StatCard label="Cartons" value={cartonCount} />
        <StatCard label="Layouts" value={layoutCount} />
      </div>
      {layoutBreakdown.size > 0 && (
        <div className="flex flex-wrap gap-1.5">
          {Array.from(layoutBreakdown.entries()).map(([layoutId, count]) => (
            <span
              key={layoutId}
              className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-slate-100 text-xs text-slate-600"
            >
              {layoutNames.get(layoutId) ?? layoutId.slice(0, 8)}
              <span className="font-medium text-slate-800">{count}</span>
            </span>
          ))}
        </div>
      )}
    </div>
  );
}

function StatCard({ label, value }: { label: string; value: number }) {
  return (
    <div className="bg-slate-50 rounded-lg px-3 py-2 min-w-[100px]">
      <div className="text-lg font-semibold text-slate-800">{value.toLocaleString()}</div>
      <div className="text-xs text-slate-500">{label}</div>
    </div>
  );
}
