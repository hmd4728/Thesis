import { useEffect } from 'react';
import { useStore } from '../../../store/useStore';
import { WarehouseScene } from '../../Warehouse3D/WarehouseScene';
import type { Carton } from '../../../types';

interface Props {
  cartons: Carton[];
}

export function WarehouseView3D({ cartons }: Props) {
  const layout = useStore(s => s.layout);
  const setHighlightedSkuCartons = useStore(s => s.setHighlightedSkuCartons);

  useEffect(() => {
    const ids = new Set(cartons.map(c => c.id));
    setHighlightedSkuCartons(ids);
    return () => setHighlightedSkuCartons(new Set());
  }, [cartons, setHighlightedSkuCartons]);

  if (!layout) {
    return (
      <div className="flex items-center justify-center h-full text-slate-400 text-sm">
        Load a layout from the Warehouse tab to use 3D view
      </div>
    );
  }

  return (
    <div className="h-full relative">
      <WarehouseScene />
    </div>
  );
}
