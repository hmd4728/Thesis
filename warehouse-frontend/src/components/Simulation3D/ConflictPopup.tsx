import { X } from 'lucide-react';
import { useStore } from '../../store/useStore';

export function ConflictPopup() {
  const conflict = useStore((s) => s.selectedConflict);
  const setSelectedConflict = useStore((s) => s.setSelectedConflict);

  if (!conflict) return null;

  return (
    <div className="absolute left-1/2 top-1/2 z-30 w-[320px] -translate-x-1/2 -translate-y-1/2 border border-[#ff4f4f] bg-black/95 text-[#dfded8] shadow-[0_0_28px_rgba(255,79,79,0.45)]">
      <div className="flex items-center justify-between border-b border-[#ff4f4f] px-3 py-2 text-xs font-semibold tracking-wide text-[#ff7373]">
        <span>CONFLICT DETECTED</span>
        <button
          type="button"
          onClick={() => setSelectedConflict(null)}
          className="text-[#ff7373] hover:text-white"
          title="Close"
        >
          <X size={14} />
        </button>
      </div>
      <div className="grid grid-cols-[110px_1fr] gap-y-2 px-3 py-3 text-xs">
        <span className="text-[#a8a59d]">Type</span>
        <span className="font-mono text-[#ff7373]">{conflict.conflictType.toUpperCase()}</span>
        <span className="text-[#a8a59d]">Resolution</span>
        <span className="font-mono">{conflict.resolution.toUpperCase()}</span>
        <span className="text-[#a8a59d]">Timestep</span>
        <span className="font-mono">t = {conflict.t}</span>
        <span className="text-[#a8a59d]">Cell</span>
        <span className="font-mono">
          ({conflict.coordinate.x}, {conflict.coordinate.y})
        </span>
        <span className="text-[#a8a59d]">Vehicle</span>
        <span className="font-mono">{conflict.vehicleCode}</span>
      </div>
    </div>
  );
}
