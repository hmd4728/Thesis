import { X, Eye, EyeOff } from 'lucide-react';
import { useStore } from '../../store/useStore';
import { VEHICLE_SIM_STATUS_COLOR, type VehicleSimStatus } from '../../types';
import { deriveSimStatus } from '../../utils/simStatus';

export function VehicleDetailDrawer() {
  const code = useStore((s) => s.selectedVehicleDetail);
  const setSelected = useStore((s) => s.setSelectedVehicleDetail);
  const paths = useStore((s) => s.simulationPaths);
  const currentStep = useStore((s) => s.currentStep);
  const followVehicle = useStore((s) => s.followVehicle);
  const setFollowVehicle = useStore((s) => s.setFollowVehicle);

  if (!code) return null;
  const vehicle = paths.find((v) => v.code === code);
  if (!vehicle) return null;

  const status: VehicleSimStatus = deriveSimStatus(vehicle, currentStep);
  const stepIdx = Math.min(currentStep, vehicle.path.length - 1);
  const step = vehicle.path[stepIdx];
  const cartons = vehicle.job?.cartons ?? [];
  const isFollowed = followVehicle === code;

  return (
    <div className="absolute bottom-5 left-5 z-30 w-[340px] border border-[#8d5d00] bg-black/92 text-[#dfded8] shadow-[0_0_24px_rgba(0,0,0,0.6)]">
      <div className="flex items-center justify-between border-b border-[#8d5d00] px-3 py-2 text-xs font-semibold tracking-wide text-[#d7c65d]">
        <span>VEHICLE {code}</span>
        <button
          type="button"
          onClick={() => setSelected(null)}
          className="text-[#d7c65d] hover:text-white"
          title="Close"
        >
          <X size={14} />
        </button>
      </div>
      <div className="grid grid-cols-[110px_1fr] gap-y-2 px-3 py-3 text-xs">
        <span className="text-[#a8a59d]">Status</span>
        <span className="flex items-center gap-2 font-mono uppercase">
          <span
            className="inline-block h-2.5 w-2.5 rounded-full"
            style={{ background: VEHICLE_SIM_STATUS_COLOR[status] }}
          />
          {status.replace(/_/g, ' ')}
        </span>
        <span className="text-[#a8a59d]">Step</span>
        <span className="font-mono">{stepIdx} / {vehicle.path.length - 1}</span>
        <span className="text-[#a8a59d]">Action</span>
        <span className="font-mono uppercase">{step?.action ?? '—'}</span>
        <span className="text-[#a8a59d]">Position</span>
        <span className="font-mono">({step?.x ?? '—'}, {step?.y ?? '—'})</span>
        <span className="text-[#a8a59d]">Cartons</span>
        <span className="font-mono">{cartons.length}</span>
      </div>
      <div className="max-h-[180px] overflow-y-auto border-t border-[#8d5d00] px-3 py-2 text-[11px]">
        {cartons.length === 0 && (
          <div className="text-[#a8a59d]">No cartons assigned.</div>
        )}
        {cartons.map((c, i) => (
          <div key={i} className="flex items-center justify-between border-b border-[#3a2d11] py-1 last:border-b-0">
            <span className="font-mono">#{i + 1}</span>
            <span className="font-mono text-[#a8a59d]">
              shelf {c.shelfOrder} · z{c.coordinate?.z ?? 1}
            </span>
          </div>
        ))}
      </div>
      <div className="flex border-t border-[#8d5d00]">
        <button
          type="button"
          onClick={() => setFollowVehicle(isFollowed ? null : code)}
          className={`flex flex-1 items-center justify-center gap-2 px-3 py-2 text-xs font-semibold uppercase ${
            isFollowed
              ? 'bg-[#d7c65d] text-black'
              : 'bg-black text-[#d7c65d] hover:bg-[#1e1606]'
          }`}
        >
          {isFollowed ? <EyeOff size={13} /> : <Eye size={13} />}
          {isFollowed ? 'Stop following' : 'Follow camera'}
        </button>
      </div>
    </div>
  );
}
