import { useEffect, useRef } from 'react';
import { useStore } from '../../store/useStore';
import { Play, Pause, RotateCcw, ChevronRight, ChevronLeft } from 'lucide-react';

export function SimulationControls() {
  const { simulationPaths, isPlaying, setIsPlaying, speed, setSpeed,
    currentStep, setCurrentStep, totalSteps, selectedAlgorithm, resetSimulation } = useStore();

  const intervalRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    if (isPlaying && currentStep < totalSteps - 1) {
      intervalRef.current = setInterval(() => {
        useStore.getState().setCurrentStep(Math.min(useStore.getState().currentStep + 1, totalSteps - 1));
        if (useStore.getState().currentStep >= totalSteps - 1) {
          useStore.getState().setIsPlaying(false);
        }
      }, 200 / speed);
    } else if (intervalRef.current) {
      clearInterval(intervalRef.current);
      intervalRef.current = null;
    }
    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current);
    };
  }, [isPlaying, speed, totalSteps, currentStep]);

  if (simulationPaths.length === 0) return null;

  const progress = totalSteps > 0 ? (currentStep / (totalSteps - 1)) * 100 : 0;

  return (
    <div className="absolute bottom-4 right-4 bg-white/95 backdrop-blur rounded-xl shadow-lg border border-slate-200 p-3 flex flex-col gap-2 min-w-[300px]">
      <div className="flex items-center justify-between text-xs">
        <span className="font-semibold text-slate-700">
          {selectedAlgorithm === 'ca' ? 'Cooperative A*' : selectedAlgorithm?.toUpperCase()} Simulation
        </span>
        <span className="text-slate-500 font-mono">{currentStep}/{totalSteps - 1}</span>
      </div>

      {/* Progress bar */}
      <div className="w-full bg-slate-200 rounded-full h-1.5 cursor-pointer"
        onClick={(e) => {
          const rect = e.currentTarget.getBoundingClientRect();
          const pct = (e.clientX - rect.left) / rect.width;
          setCurrentStep(Math.floor(pct * (totalSteps - 1)));
        }}>
        <div className="bg-indigo-500 h-1.5 rounded-full transition-all" style={{ width: `${progress}%` }} />
      </div>

      <div className="flex flex-col gap-1.5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-1">
            <button onClick={resetSimulation}
              className="p-1.5 rounded hover:bg-slate-100 text-slate-500" title="Reset">
              <RotateCcw size={16} />
            </button>
            <button onClick={() => setCurrentStep(Math.max(0, currentStep - 1))}
              className="p-1.5 rounded hover:bg-slate-100 text-slate-500" title="Step back">
              <ChevronLeft size={16} />
            </button>
            <button
              onClick={() => setIsPlaying(!isPlaying)}
              className="p-2 rounded-full bg-indigo-600 hover:bg-indigo-700 text-white shadow"
            >
              {isPlaying ? <Pause size={16} /> : <Play size={16} />}
            </button>
            <button onClick={() => setCurrentStep(Math.min(totalSteps - 1, currentStep + 1))}
              className="p-1.5 rounded hover:bg-slate-100 text-slate-500" title="Step forward">
              <ChevronRight size={16} />
            </button>
          </div>
          <div className="flex items-center gap-1">
            {[0.5, 1, 2, 4].map(s => (
              <button key={s}
                onClick={() => setSpeed(s)}
                className={`text-xs px-2 py-1 rounded ${speed === s ? 'bg-indigo-100 text-indigo-700 font-semibold' : 'text-slate-500 hover:bg-slate-100'}`}
              >
                {s}x
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
