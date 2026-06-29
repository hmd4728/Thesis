import { useState, useEffect, useMemo, useCallback } from 'react';
import { Upload } from 'lucide-react';
import { api } from '../../api/client';
import { useStore } from '../../store/useStore';
import { errorText, toast } from '../../utils/toast';
import {
  parseProductsXlsx, parseProductsCsv,
  parseCartonsXlsx, parseCartonsCsv, parseCartonsJson,
} from '../../utils/parsers';
import { inferBlocksFromMatrix } from '../../utils/coordinates';
import type { Product, Carton, LayoutSummary, LayoutData } from '../../types';
import { ProductTable } from './inventory/ProductTable';
import { ProductSummary } from './inventory/ProductSummary';
import { HeatmapGrid } from './inventory/HeatmapGrid';
import { CartonTable } from './inventory/CartonTable';

interface ProductStats {
  cartonCount: number;
  totalQty: number;
  layouts: Set<string>;
}

export function InventoryDashboard() {
  const [allProducts, setAllProducts] = useState<Product[]>([]);
  const [allCartons, setAllCartons] = useState<Carton[]>([]);
  const [availableLayouts, setAvailableLayouts] = useState<LayoutSummary[]>([]);
  const [selectedSku, setSelectedSku] = useState<string | null>(null);
  const [skuCartons, setSkuCartons] = useState<Carton[]>([]);
  const [layoutFilter, setLayoutFilter] = useState<string>('');
  const [viewMode, setViewMode] = useState<'2d' | 'cartons'>('2d');
  const [searchQuery, setSearchQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [selectedLayout, setSelectedLayout] = useState<LayoutData | null>(null);

  const storeLayout = useStore(s => s.layout);
  const storeBlocks = useStore(s => s.blocks);

  useEffect(() => {
    Promise.all([api.products(), api.cartons(), api.layouts()])
      .then(([products, cartons, layouts]) => {
        setAllProducts(products);
        setAllCartons(cartons);
        setAvailableLayouts(layouts);
      })
      .catch(() => {})
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    if (!selectedSku) {
      setSkuCartons([]);
      return;
    }
    api.cartonsBySku(selectedSku).then(setSkuCartons).catch(() => setSkuCartons([]));
  }, [selectedSku]);

  useEffect(() => {
    if (!layoutFilter) {
      setSelectedLayout(null);
      return;
    }
    if (storeLayout?.id === layoutFilter) {
      setSelectedLayout(storeLayout);
      return;
    }
    api.layout(layoutFilter)
      .then(record => setSelectedLayout(record.layout))
      .catch(() => setSelectedLayout(null));
  }, [layoutFilter, storeLayout]);

  const productStats = useMemo(() => {
    const map = new Map<string, ProductStats>();
    for (const c of allCartons) {
      const existing = map.get(c.sku) ?? { cartonCount: 0, totalQty: 0, layouts: new Set<string>() };
      existing.cartonCount++;
      existing.totalQty += c.quantity;
      if (c.layoutId) existing.layouts.add(c.layoutId);
      map.set(c.sku, existing);
    }
    return map;
  }, [allCartons]);

  const layoutNames = useMemo(() => {
    const map = new Map<string, string>();
    for (const l of availableLayouts) {
      map.set(l.id, l.name);
    }
    return map;
  }, [availableLayouts]);

  const filteredProducts = useMemo(() => {
    let result = allProducts;
    if (layoutFilter) {
      const skusInLayout = new Set(
        allCartons.filter(c => c.layoutId === layoutFilter).map(c => c.sku)
      );
      result = result.filter(p => skusInLayout.has(p.sku));
    }
    if (searchQuery) {
      const q = searchQuery.toLowerCase();
      result = result.filter(
        p => p.name.toLowerCase().includes(q) || p.sku.toLowerCase().includes(q)
      );
    }
    return result;
  }, [allProducts, allCartons, layoutFilter, searchQuery]);

  const filteredSkuCartons = useMemo(() => {
    if (!layoutFilter) return skuCartons;
    return skuCartons.filter(c => c.layoutId === layoutFilter);
  }, [skuCartons, layoutFilter]);

  const selectedProduct = useMemo(
    () => allProducts.find(p => p.sku === selectedSku),
    [allProducts, selectedSku]
  );

  const handleSelectSku = useCallback((sku: string) => {
    setSelectedSku(prev => (prev === sku ? null : sku));
  }, []);

  const filteredLayoutCartons = useMemo(() => {
    if (!layoutFilter) return allCartons;
    return allCartons.filter(c => c.layoutId === layoutFilter);
  }, [allCartons, layoutFilter]);

  const handleCartonsChange = useCallback((updated: Carton[]) => {
    setAllCartons(updated);
    useStore.getState().setCartons(updated);
  }, []);

  const handleImportProducts = useCallback(async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const ext = file.name.slice(file.name.lastIndexOf('.')).toLowerCase();
    try {
      let parsed: Product[];
      if (ext === '.xlsx' || ext === '.xls') {
        const buffer = await file.arrayBuffer();
        parsed = parseProductsXlsx(buffer);
      } else if (ext === '.csv') {
        parsed = parseProductsCsv(await file.text());
      } else {
        const data = JSON.parse(await file.text());
        parsed = data.map((p: Record<string, unknown>, i: number) => ({
          id: `prod-${i + 1}`,
          name: String(p.name || ''),
          sku: String(p.sku || ''),
          quantity: Number(p.quantity) || 0,
        }));
      }
      const imported = await api.importProducts(parsed);
      setAllProducts(imported);
      useStore.getState().setProducts(imported);
      toast.success(`${imported.length} products imported.`);
    } catch (err) {
      toast.error(`Error importing products: ${errorText(err)}`);
    }
    e.target.value = '';
  }, []);

  const handleImportCartons = useCallback(async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const layout = useStore.getState().layout;
    if (!layout?.id) {
      toast.error('Select a saved layout first.');
      return;
    }
    let blocks = useStore.getState().blocks;
    if (blocks.length === 0 && layout.matrix?.length) {
      blocks = inferBlocksFromMatrix(layout.matrix);
      useStore.getState().setBlocks(blocks);
    }
    if (blocks.length === 0) {
      toast.error('No block data available and cannot be inferred from layout.');
      return;
    }
    const ext = file.name.slice(file.name.lastIndexOf('.')).toLowerCase();
    try {
      let parsed: Carton[];
      if (ext === '.xlsx' || ext === '.xls') {
        const buffer = await file.arrayBuffer();
        parsed = parseCartonsXlsx(buffer, blocks);
      } else if (ext === '.csv') {
        parsed = parseCartonsCsv(await file.text(), blocks);
      } else {
        parsed = parseCartonsJson(await file.text());
      }
      const imported = await api.importCartons(parsed.map(c => ({ ...c, layoutId: layout.id! })));
      setAllCartons(imported);
      useStore.getState().setCartons(imported);
      toast.success(`${imported.length} cartons imported.`);
    } catch (err) {
      toast.error(`Error importing cartons: ${errorText(err)}`);
    }
    e.target.value = '';
  }, []);

  const heatmapLayout = selectedLayout ?? storeLayout;

  if (loading) {
    return (
      <div className="h-full flex items-center justify-center text-slate-400">
        Loading inventory data...
      </div>
    );
  }

  return (
    <div className="h-full flex flex-col bg-white">
      {/* Header */}
      <div className="border-b border-slate-200 px-6 py-3 flex items-center justify-between shrink-0">
        <h1 className="text-lg font-semibold text-slate-800">Inventory Distribution</h1>
        <div className="flex items-center gap-3">
          <label className="text-xs px-3 py-1.5 bg-slate-100 hover:bg-slate-200 rounded-md cursor-pointer flex items-center gap-1.5 transition-colors">
            <Upload size={14} /> Products
            <input type="file" accept=".xlsx,.csv,.json" className="hidden" onChange={handleImportProducts} />
          </label>
          <label className="text-xs px-3 py-1.5 bg-slate-100 hover:bg-slate-200 rounded-md cursor-pointer flex items-center gap-1.5 transition-colors">
            <Upload size={14} /> Cartons
            <input type="file" accept=".xlsx,.csv,.json" className="hidden" onChange={handleImportCartons} />
          </label>
          <select
            value={layoutFilter}
            onChange={e => setLayoutFilter(e.target.value)}
            className="text-sm border border-slate-300 rounded-md px-2.5 py-1.5 focus:outline-none focus:ring-2 focus:ring-indigo-500 bg-white"
          >
            <option value="">All Layouts</option>
            {availableLayouts.map(l => (
              <option key={l.id} value={l.id}>{l.name}</option>
            ))}
          </select>
          <div className="text-xs text-slate-400">
            {allProducts.length} products / {allCartons.length} cartons
          </div>
        </div>
      </div>

      {/* Content */}
      <div className="flex-1 flex overflow-hidden">
        {/* Left: Product table */}
        <div className="w-1/3 border-r border-slate-200 flex flex-col overflow-hidden">
          <ProductTable
            products={filteredProducts}
            stats={productStats}
            selectedSku={selectedSku}
            onSelect={handleSelectSku}
            searchQuery={searchQuery}
            onSearchChange={setSearchQuery}
          />
        </div>

        {/* Right: Distribution view */}
        <div className="w-2/3 flex flex-col overflow-hidden">
          {selectedSku && selectedProduct ? (
            <>
              <ProductSummary
                sku={selectedSku}
                productName={selectedProduct.name}
                cartons={filteredSkuCartons}
                stats={productStats.get(selectedSku)}
                layoutNames={layoutNames}
              />
              <div className="flex-1 relative overflow-hidden">
                {viewMode === '2d' && (
                  <HeatmapGrid cartons={filteredSkuCartons} layout={heatmapLayout} />
                )}
                {viewMode === 'cartons' && layoutFilter && (
                  <CartonTable
                    cartons={filteredLayoutCartons}
                    blocks={storeBlocks}
                    layoutId={layoutFilter}
                    skuFilter={selectedSku}
                    onCartonsChange={handleCartonsChange}
                  />
                )}
                {viewMode === 'cartons' && !layoutFilter && (
                  <div className="flex items-center justify-center h-full text-slate-400 text-sm">
                    Select a layout to manage cartons
                  </div>
                )}
                <div className="absolute top-3 right-3 z-10 flex bg-white/90 backdrop-blur rounded-lg shadow-sm border border-slate-200 overflow-hidden text-xs">
                  {(['2d', 'cartons'] as const).map(mode => (
                    <button
                      key={mode}
                      onClick={() => setViewMode(mode)}
                      className={`px-3 py-1.5 font-medium transition-colors ${
                        viewMode === mode
                          ? 'bg-indigo-500 text-white'
                          : 'text-slate-600 hover:bg-slate-100'
                      }`}
                    >
                      {mode === '2d' ? '2D Heatmap' : 'Cartons'}
                    </button>
                  ))}
                </div>
              </div>
            </>
          ) : layoutFilter ? (
            <div className="flex-1 flex flex-col overflow-hidden">
              <CartonTable
                cartons={filteredLayoutCartons}
                blocks={storeBlocks}
                layoutId={layoutFilter}
                skuFilter={null}
                onCartonsChange={handleCartonsChange}
              />
            </div>
          ) : (
            <div className="flex-1 flex items-center justify-center text-slate-400 text-sm">
              <div className="text-center">
                <div className="text-4xl mb-3 opacity-30">&#x1f4e6;</div>
                <div>Select a product or layout to view inventory</div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
