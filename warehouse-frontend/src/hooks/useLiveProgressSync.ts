import { useEffect, useRef } from 'react';
import { useStore } from '../store/useStore';
import { api } from '../api/client';

/**
 * During live execution, watches currentStep and fires backend calls
 * (updatePickProgress / finishJob) as vehicles reach pick and completion steps.
 * Idempotent: tracks synced picks/finishes in the store to avoid duplicate calls.
 */
export function useLiveProgressSync() {
  const isLive = useStore(s => s.isLiveExecution);
  const paths = useStore(s => s.simulationPaths);
  const currentStep = useStore(s => s.currentStep);
  const layout = useStore(s => s.layout);
  const syncedPicks = useStore(s => s.syncedPicks);
  const syncedFinishes = useStore(s => s.syncedFinishes);
  const addSyncedPick = useStore(s => s.addSyncedPick);
  const addSyncedFinish = useStore(s => s.addSyncedFinish);
  const setVehicles = useStore(s => s.setVehicles);
  const setWaves = useStore(s => s.setWaves);
  const setOrders = useStore(s => s.setOrders);

  // Debounce refresh so we don't hammer the backend every step.
  const refreshTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    if (!isLive || !layout?.id || paths.length === 0) return;

    const pendingPicks: { vehicleCode: string; cartonId: string; key: string }[] = [];
    const pendingFinishes: { vehicleCode: string }[] = [];

    for (const vehicle of paths) {
      let pickIdx = 0;
      let lastPickStep = -1;

      for (let i = 0; i < vehicle.path.length; i++) {
        const step = vehicle.path[i];
        if (step.action === 'pick') {
          lastPickStep = i;
          if (i <= currentStep) {
            const carton = vehicle.job.cartons[pickIdx];
            if (carton) {
              const key = `${vehicle.code}:${carton.id}`;
              if (!syncedPicks.has(key)) {
                pendingPicks.push({ vehicleCode: vehicle.code, cartonId: carton.id, key });
              }
            }
          }
          pickIdx++;
        }
      }

      // Vehicle is finished when simulation has passed its last step.
      const vehicleDone = currentStep >= vehicle.path.length - 1;
      const allPicksReached = lastPickStep >= 0 && currentStep >= lastPickStep;
      if (vehicleDone && allPicksReached && !syncedFinishes.has(vehicle.code)) {
        pendingFinishes.push({ vehicleCode: vehicle.code });
      }
    }

    if (pendingPicks.length === 0 && pendingFinishes.length === 0) return;

    const layoutId = layout.id;

    // Fire API calls sequentially per pick, then finishes.
    (async () => {
      for (const pick of pendingPicks) {
        try {
          await api.updatePickProgress(layoutId, pick.vehicleCode, pick.cartonId);
          addSyncedPick(pick.key);
        } catch {
          // Silently skip — may already be picked or job finished.
        }
      }
      for (const finish of pendingFinishes) {
        try {
          await api.finishJob(layoutId, finish.vehicleCode);
          addSyncedFinish(finish.vehicleCode);
        } catch {
          // Silently skip — may already be finished.
        }
      }

      // Debounced refresh of vehicles/waves/orders to reflect new statuses.
      if (refreshTimer.current) clearTimeout(refreshTimer.current);
      refreshTimer.current = setTimeout(async () => {
        try {
          const [vehicles, waves, orders] = await Promise.all([
            api.vehicles(layoutId),
            api.waves(),
            api.orders(),
          ]);
          setVehicles(vehicles);
          setWaves(waves);
          setOrders(orders);
        } catch {
          // Non-critical — UI will catch up on next sync.
        }
      }, 500);
    })();
  }, [isLive, currentStep, paths, layout, syncedPicks, syncedFinishes,
      addSyncedPick, addSyncedFinish, setVehicles, setWaves, setOrders]);
}
