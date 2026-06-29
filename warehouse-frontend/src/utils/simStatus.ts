import type { VehicleSimStatus, VehicleWithJob } from '../types';

/**
 * Derive a runtime sim status for a vehicle based on its current step + history.
 * Mirrors the visual picking lifecycle: idle, moving to pick, picking, moving to drop-off, dropping, returning.
 */
export function deriveSimStatus(vehicle: VehicleWithJob, currentStep: number): VehicleSimStatus {
  const steps = vehicle.path;
  if (!steps || steps.length === 0) return 'idle';

  const idx = Math.min(currentStep, steps.length - 1);
  const here = steps[idx];
  if (!here) return 'idle';

  // Past-action scan: has the vehicle picked or dropped before now?
  let picked = false;
  let dropped = false;
  for (let i = 0; i <= idx; i++) {
    const a = steps[i]?.action;
    if (a === 'pick') picked = true;
    if (a === 'drop') {
      dropped = true;
      picked = false; // drop completes current carry
    }
  }

  if (here.action === 'pick') return 'picking_up';
  if (here.action === 'drop') return 'dropping';

  // Look-ahead: is the next non-move action a pick or drop?
  let lookahead: 'pick' | 'drop' | null = null;
  for (let i = idx + 1; i < steps.length; i++) {
    const a = steps[i]?.action;
    if (a === 'pick' || a === 'drop') {
      lookahead = a;
      break;
    }
  }

  if (picked) {
    // Carrying a picked carton to the drop zone.
    return 'dropping_off';
  }
  if (lookahead === 'pick') return 'moving_to_pick';
  if (dropped && !lookahead) return 'returning';
  return 'idle';
}

/**
 * Has the vehicle picked but not yet dropped at the current step? Used to render carton on fork.
 */
export function isCarryingCarton(vehicle: VehicleWithJob, currentStep: number): boolean {
  const steps = vehicle.path;
  if (!steps) return false;
  let carrying = false;
  for (let i = 0; i <= Math.min(currentStep, steps.length - 1); i++) {
    const a = steps[i]?.action;
    if (a === 'pick') carrying = true;
    if (a === 'drop') carrying = false;
  }
  return carrying;
}
