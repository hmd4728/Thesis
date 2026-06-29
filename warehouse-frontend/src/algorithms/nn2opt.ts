import type { AlgoCarton, Job, XyCoordinate } from '../types';

const manhattan = (a: XyCoordinate, b: XyCoordinate) =>
  Math.abs(a.x - b.x) + Math.abs(a.y - b.y);

function nearestNeighbor(cartons: AlgoCarton[], start: XyCoordinate, drop: XyCoordinate): AlgoCarton[] {
  const remaining = [...cartons];
  const ordered: AlgoCarton[] = [];
  let current = start;

  while (remaining.length > 0) {
    let nearestIndex = 0;
    let minDist = Infinity;

    for (let i = 0; i < remaining.length; i++) {
      const d = manhattan(current, remaining[i].coordinate);
      if (d < minDist) {
        minDist = d;
        nearestIndex = i;
      }
    }

    const next = remaining.splice(nearestIndex, 1)[0];
    ordered.push(next);
    current = drop;
  }

  return ordered;
}

function calculateRouteDistance(cartons: AlgoCarton[], start: XyCoordinate, drop: XyCoordinate): number {
  if (cartons.length === 0) return 0;
  let total = 0;
  let current = start;
  for (const carton of cartons) {
    total += manhattan(current, carton.coordinate);
    total += manhattan(carton.coordinate, drop);
    current = drop;
  }
  return total;
}

function twoOpt(cartons: AlgoCarton[], start: XyCoordinate, drop: XyCoordinate): AlgoCarton[] {
  if (cartons.length <= 1) return cartons;
  let best = [...cartons];
  let improved = true;

  while (improved) {
    improved = false;
    for (let i = 1; i < best.length - 1; i++) {
      for (let j = i + 1; j < best.length; j++) {
        const newRoute = [
          ...best.slice(0, i),
          ...best.slice(i, j + 1).reverse(),
          ...best.slice(j + 1),
        ];
        const oldDist = calculateRouteDistance(best, start, drop);
        const newDist = calculateRouteDistance(newRoute, start, drop);

        if (newDist < oldDist) {
          best = newRoute;
          improved = true;
        }
      }
    }
  }
  return best;
}

export function optimizeJob(job: Job, start: XyCoordinate, drop: XyCoordinate): Job {
  if (!job.cartons || job.cartons.length === 0) return { cartons: [] };
  const nnOrder = nearestNeighbor(job.cartons, start, drop);
  const optimized = twoOpt(nnOrder, start, drop);
  return { cartons: optimized };
}
