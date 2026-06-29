import { Layers, Map as MapIcon } from 'lucide-react';
import { useStore } from '../../store/useStore';

export function OverviewToggle() {
  const topDown = useStore((s) => s.topDownMode);
  const setTopDown = useStore((s) => s.setTopDownMode);
  const showAllPaths = useStore((s) => s.showAllPaths);
  const setShowAllPaths = useStore((s) => s.setShowAllPaths);

  return (
    <div className="absolute right-5 top-16 z-20 flex flex-col gap-1 border border-[#8d5d00] bg-black/90 text-xs font-semibold tracking-wide text-[#d7c65d]">
      <button
        type="button"
        onClick={() => setTopDown(!topDown)}
        className={`flex items-center gap-2 px-3 py-2 uppercase ${
          topDown ? 'bg-[#d7c65d] text-black' : 'bg-black text-[#d7c65d] hover:bg-[#1e1606]'
        }`}
        title="Top-down overview"
      >
        <MapIcon size={13} /> {topDown ? 'Overview' : 'Perspective'}
      </button>
      <button
        type="button"
        onClick={() => setShowAllPaths(!showAllPaths)}
        className={`flex items-center gap-2 border-t border-[#8d5d00] px-3 py-2 uppercase ${
          showAllPaths ? 'bg-[#d7c65d] text-black' : 'bg-black text-[#d7c65d] hover:bg-[#1e1606]'
        }`}
        title="Show all vehicle paths"
      >
        <Layers size={13} /> Paths
      </button>
    </div>
  );
}
