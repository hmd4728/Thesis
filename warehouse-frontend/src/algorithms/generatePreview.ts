import type { AlgoCarton, XyCoordinate, VehicleWithJob, PreviewResult, Step } from '../types';
import kMeans from './kMeans';
import { optimizeJob } from './nn2opt';
import { CA } from './cooperativeAStar';
import { runCBS } from './cbs';

function generateNoConflictPlan(
  vehicles: VehicleWithJob[],
  grid: string[][],
): { code: string; path: Step[] }[] {
  const results: { code: string; path: Step[] }[] = [];

  for (const vehicle of vehicles) {
    const path: Step[] = [];
    let current = vehicle.start;

    for (const carton of vehicle.job.cartons) {
      const pickPos = { x: carton.shelfOrder % 2 === 1 ? carton.coordinate.x - 1 : carton.coordinate.x + 1, y: carton.coordinate.y };
      const toPickPath = simpleAStar(grid, current, pickPos);
      path.push(...toPickPath.map((p, i) => ({ ...p, action: (i === toPickPath.length - 1 ? 'move' : 'move') as Step['action'] })));
      path.push({ ...pickPos, action: 'pick', pickPos: carton.coordinate });

      const toDropPath = simpleAStar(grid, pickPos, vehicle.drop);
      path.push(...toDropPath.map(p => ({ ...p, action: 'move' as Step['action'] })));
      path.push({ ...vehicle.drop, action: 'drop' });
      current = vehicle.drop;
    }

    const backPath = simpleAStar(grid, current, vehicle.start);
    path.push(...backPath.map(p => ({ ...p, action: 'move' as Step['action'] })));
    results.push({ code: vehicle.code, path });
  }

  return results;
}

function simpleAStar(grid: string[][], start: XyCoordinate, goal: XyCoordinate): XyCoordinate[] {
  const open: { x: number; y: number; g: number; f: number; parent?: typeof open[0] }[] = [];
  const closed = new Set<string>();
  open.push({ x: start.x, y: start.y, g: 0, f: Math.abs(start.x - goal.x) + Math.abs(start.y - goal.y) });

  while (open.length) {
    open.sort((a, b) => a.f - b.f);
    const current = open.shift()!;
    if (current.x === goal.x && current.y === goal.y) {
      const path: XyCoordinate[] = [];
      let temp: typeof current | undefined = current;
      while (temp) { path.unshift({ x: temp.x, y: temp.y }); temp = temp.parent; }
      return path;
    }
    const key = `${current.x},${current.y}`;
    if (closed.has(key)) continue;
    closed.add(key);

    for (const [dx, dy] of [[0, 1], [1, 0], [0, -1], [-1, 0]]) {
      const nx = current.x + dx;
      const ny = current.y + dy;
      if (nx < 0 || ny < 0 || ny >= grid.length || nx >= grid[0].length) continue;
      if (grid[ny][nx] === '6' || grid[ny][nx] === 'y') continue;
      const nk = `${nx},${ny}`;
      if (closed.has(nk)) continue;
      open.push({ x: nx, y: ny, g: current.g + 1, f: current.g + 1 + Math.abs(nx - goal.x) + Math.abs(ny - goal.y), parent: current });
    }
  }
  return [start, goal];
}

function detectConflictsFromPaths(result: { code: string; path: Step[] }[]) {
  const conflicts: { codes: string[]; t: number; x: number; y: number }[] = [];
  const occupancy = new Map<string, string[]>();
  for (const vehicle of result) {
    vehicle.path.forEach((step, t) => {
      const key = `${step.x},${step.y},${t}`;
      if (!occupancy.has(key)) occupancy.set(key, []);
      occupancy.get(key)!.push(vehicle.code);
    });
  }
  for (const [key, codes] of occupancy.entries()) {
    if (codes.length > 1) {
      const [x, y, t] = key.split(',').map(Number);
      conflicts.push({ codes, t, x, y });
    }
  }
  return conflicts.sort((a, b) => a.t - b.t);
}

export function generatePreviewPlan(
  cartons: AlgoCarton[],
  vehicles: { startPos: XyCoordinate; code: string }[],
  dropPos: XyCoordinate,
  grid: string[][],
): PreviewResult {
  // Collect all drop zone cells from grid; fall back to single dropPos.
  const dropZoneCells: XyCoordinate[] = [];
  grid.forEach((row, y) => {
    row.forEach((cell, x) => {
      if (cell.toLowerCase() === 'y') dropZoneCells.push({ x, y });
    });
  });
  if (dropZoneCells.length === 0) dropZoneCells.push(dropPos);

  const jobs = kMeans(cartons, vehicles.length);

  const optimizedJobs = jobs.map((job, index) =>
    optimizeJob(job, vehicles[index].startPos, dropZoneCells[index % dropZoneCells.length]),
  );

  const makeVehicles = (): VehicleWithJob[] => optimizedJobs.map((job, idx) => ({
    code: vehicles[idx].code,
    start: vehicles[idx].startPos,
    drop: dropZoneCells[idx % dropZoneCells.length],
    job,
    path: [],
    conflicts: [],
  }));

  const noConflictResult = generateNoConflictPlan(makeVehicles(), grid);
  const noConflictMetrics = calculateSimpleMetrics(noConflictResult);

  const cooperativeAStarResult = CA(grid, makeVehicles());

  let cbsVehicles: VehicleWithJob[];
  try {
    cbsVehicles = runCBS(grid, makeVehicles());
  } catch {
    cbsVehicles = cooperativeAStarResult.vehicles.map(v => ({ ...v }));
  }

  const cbsMetrics = calculateCBSMetrics(cbsVehicles);

  return {
    noConflictResult: {
      ...noConflictMetrics,
      conflictsToResolve: detectConflictsFromPaths(noConflictResult),
    },
    cooperativeAStarResult: {
      metrics: cooperativeAStarResult.metrics,
      vehicles: cooperativeAStarResult.vehicles,
    },
    cbsResult: {
      metrics: cbsMetrics,
      vehicles: cbsVehicles,
    },
  };
}

function calculateSimpleMetrics(result: { code: string; path: Step[] }[]) {
  let estimatedPickingTime = 0;
  let totalPathLength = 0;
  const pathLengths: number[] = [];
  for (const v of result) {
    if (v.path.length > estimatedPickingTime) estimatedPickingTime = v.path.length;
    const pl = v.path.filter(s => s.action === 'move').length;
    totalPathLength += pl;
    pathLengths.push(pl);
  }
  return {
    estimatedPickingTime,
    totalPathLength,
    averagePathLength: pathLengths.length > 0 ? pathLengths.reduce((a, b) => a + b, 0) / pathLengths.length : 0,
  };
}

function calculateCBSMetrics(vehicles: VehicleWithJob[]) {
  let estimatedPickingTime = 0;
  let totalPathLength = 0;
  let idleSteps = 0;
  let estimatedVehiclesStoppingTime = 0;
  const pathLengths: number[] = [];
  for (const v of vehicles) {
    if (v.path.length > estimatedPickingTime) estimatedPickingTime = v.path.length;
    const idle = v.path.filter(s => s.action === 'stop').length;
    idleSteps += idle;
    estimatedVehiclesStoppingTime += idle;
    const pl = v.path.filter(s => s.action === 'move').length;
    totalPathLength += pl;
    pathLengths.push(pl);
  }
  return {
    estimatedPickingTime,
    totalPathLength,
    averagePathLength: pathLengths.length > 0 ? pathLengths.reduce((a, b) => a + b, 0) / pathLengths.length : 0,
    idleSteps,
    estimatedVehiclesStoppingTime,
  };
}
