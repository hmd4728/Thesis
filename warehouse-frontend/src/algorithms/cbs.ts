import type { Job, VehicleWithJob, XyCoordinate } from '../types';
import { PriorityQueue } from './priorityQueue';
import { getPickPos } from './getPickPos';

type Pos = XyCoordinate;
type CBSStep = Pos & { action: 'move' | 'stop' | 'pick' | 'drop'; t: number; pickPos?: Pos; parent?: CBSStep };
type Constraint = { x: number; y: number; t: number; vehicleCode: string };
type CBSNode = { paths: Record<string, CBSStep[]>; constraints: Constraint[] };

const heuristic = (a: Pos, b: Pos) => Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
const DIRS: Pos[] = [{ x: 0, y: 1 }, { x: 1, y: 0 }, { x: 0, y: -1 }, { x: -1, y: 0 }, { x: 0, y: 0 }];

function isConstrained(pos: Pos, t: number, vehicleCode: string, constraints: Constraint[]): boolean {
  return constraints.some(c => c.x === pos.x && c.y === pos.y && c.t === t && c.vehicleCode === vehicleCode);
}

function cbsAStar(
  grid: string[][], start: Pos, goal: Pos, startTime: number,
  vehicleCode: string, constraints: Constraint[], action: 'move' | 'stop' | 'pick' | 'drop',
): CBSStep[] | null {
  const open = new PriorityQueue<CBSStep>();
  open.enqueue({ ...start, t: startTime, action }, heuristic(start, goal));
  const closed = new Set<string>();

  while (open.length) {
    const current = open.dequeue()!;
    const key = `${current.x},${current.y},${current.t}`;
    if (closed.has(key)) continue;
    closed.add(key);

    if (current.x === goal.x && current.y === goal.y) {
      const path: CBSStep[] = [];
      let temp: CBSStep | undefined = current;
      while (temp) { path.unshift(temp); temp = temp.parent; }
      return path;
    }

    for (const dir of DIRS) {
      const next: Pos = { x: current.x + dir.x, y: current.y + dir.y };
      const nt = current.t + 1;
      if (next.x < 0 || next.y < 0 || next.x >= grid[0].length || next.y >= grid.length ||
          grid[next.y][next.x] === '6' || grid[next.y][next.x] === 'y' ||
          isConstrained(next, nt, vehicleCode, constraints)) continue;

      open.enqueue({
        ...next, t: nt,
        action: dir.x === 0 && dir.y === 0 ? 'stop' : 'move',
        parent: current,
      }, nt + heuristic(next, goal));
    }
  }
  return null;
}

function detectConflict(paths: Record<string, CBSStep[]>) {
  const map = new Map<string, string>();
  const maxT = Math.max(...Object.values(paths).map(p => p[p.length - 1].t));

  for (let t = 0; t <= maxT; t++) {
    map.clear();
    for (const [code, path] of Object.entries(paths)) {
      const step = path.find(s => s.t === t) ?? path[path.length - 1];
      const key = `${step.x},${step.y}`;
      if (map.has(key)) return { a: map.get(key)!, b: code, x: step.x, y: step.y, t };
      map.set(key, code);
    }
  }

  for (let t = 1; t <= maxT; t++) {
    const entries = Object.entries(paths);
    for (let i = 0; i < entries.length; i++) {
      const [codeA, pathA] = entries[i];
      const prevA = pathA.find(s => s.t === t - 1) ?? pathA[pathA.length - 1];
      const currA = pathA.find(s => s.t === t) ?? pathA[pathA.length - 1];
      for (let j = i + 1; j < entries.length; j++) {
        const [codeB, pathB] = entries[j];
        const prevB = pathB.find(s => s.t === t - 1) ?? pathB[pathB.length - 1];
        const currB = pathB.find(s => s.t === t) ?? pathB[pathB.length - 1];
        if (prevA.x === currB.x && prevA.y === currB.y && prevB.x === currA.x && prevB.y === currA.y) {
          return { a: codeA, b: codeB, x: currA.x, y: currA.y, t, edge: true };
        }
      }
    }
  }
  return null;
}

function buildVehiclePath(grid: string[][], v: { code: string; start: Pos; drop: Pos; job: Job }, constraints: Constraint[]): CBSStep[] | null {
  const steps: CBSStep[] = [];
  let t = 0;
  let current = v.start;

  for (const carton of v.job.cartons) {
    const toCarton = cbsAStar(grid, current, getPickPos(carton), t, v.code, constraints, 'move');
    if (!toCarton) return null;
    steps.push(...toCarton);
    steps.push({ ...getPickPos(carton), action: 'pick', t: toCarton[toCarton.length - 1].t + 1, pickPos: carton.coordinate });

    const toDrop = cbsAStar(grid, getPickPos(carton), v.drop, steps[steps.length - 1].t + 1, v.code, constraints, 'move');
    if (!toDrop) return null;
    steps.push(...toDrop);
    steps.push({ ...v.drop, action: 'drop', t: toDrop[toDrop.length - 1].t + 1 });

    current = v.drop;
    t = steps[steps.length - 1].t + 1;
  }

  const back = cbsAStar(grid, current, v.start, t, v.code, constraints, 'move');
  if (!back) return null;
  steps.push(...back);
  return steps;
}

export function runCBS(grid: string[][], vehicles: VehicleWithJob[]): VehicleWithJob[] {
  const root: CBSNode = { paths: {}, constraints: [] };

  for (const v of vehicles) {
    const steps = buildVehiclePath(grid, v, root.constraints);
    if (!steps) throw new Error(`No initial path for ${v.code}`);
    root.paths[v.code] = steps;
  }

  const queue: CBSNode[] = [root];
  const visited = new Set<string>();
  let iterations = 0;
  const MAX_ITERATIONS = 500;

  while (queue.length && iterations < MAX_ITERATIONS) {
    iterations++;
    const node = queue.shift()!;
    const nodeKey = JSON.stringify(node.constraints);
    if (visited.has(nodeKey)) continue;
    visited.add(nodeKey);

    const conflict = detectConflict(node.paths);
    if (!conflict) {
      return vehicles.map(v => ({
        ...v,
        path: node.paths[v.code].map(s => ({ x: s.x, y: s.y, action: s.action, pickPos: s.pickPos })),
        conflicts: [],
      }));
    }

    for (const agent of [conflict.a, conflict.b]) {
      const newConstraints = [...node.constraints, { x: conflict.x, y: conflict.y, t: conflict.t, vehicleCode: agent }];
      const vehicle = vehicles.find(v => v.code === agent)!;
      const steps = buildVehiclePath(grid, vehicle, newConstraints);
      if (!steps) continue;
      const newPaths = { ...node.paths };
      newPaths[agent] = steps;
      queue.push({ paths: newPaths, constraints: newConstraints });
    }
  }

  return vehicles.map(v => ({
    ...v,
    path: root.paths[v.code]?.map(s => ({ x: s.x, y: s.y, action: s.action, pickPos: s.pickPos })) || [],
    conflicts: [],
  }));
}
