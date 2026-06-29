import type { Conflict, Step, VehicleWithJob, XyCoordinate } from '../types';
import { PriorityQueue } from './priorityQueue';
import { getPickPos } from './getPickPos';

type Pos = XyCoordinate;
type Constraint = { x: number; y: number; t: number; vehicleCode: string };
type EdgeConstraint = { from: Pos; to: Pos; t: number; vehicleCode: string };

type Node = Pos & {
  t: number;
  g: number;
  f: number;
  action: 'move' | 'pick' | 'stop' | 'drop';
  parent?: Node;
  pickPos?: Pos;
};

const DIRS = [[0, 1], [1, 0], [0, -1], [-1, 0], [0, 0]];
const heuristic = (a: Pos, b: Pos) => Math.abs(a.x - b.x) + Math.abs(a.y - b.y);

function aStar(
  grid: string[][],
  start: Pos,
  goal: Pos,
  constraints: Constraint[],
  startTime: number,
  action: 'pick' | 'stop' | 'move' | 'drop' = 'move',
  edgeConstraints: EdgeConstraint[] = [],
): { path: Node[]; conflicts: Conflict[] } | null {
  const open = new PriorityQueue<Node>();
  open.enqueue(
    { ...start, t: startTime, g: 0, f: heuristic(start, goal), action },
    heuristic(start, goal),
  );
  const closed = new Set<string>();
  const bestG = new Map<string, number>();
  let iterations = 0;
  const MAX_ITERS = 50000;

  const constraintTable = new Map<string, Set<{ t: number; vehicleCode: string }>>();
  constraints.forEach(({ x, y, t, vehicleCode }) => {
    const key = `${x},${y}`;
    if (!constraintTable.has(key)) constraintTable.set(key, new Set());
    constraintTable.get(key)!.add({ t, vehicleCode });
  });

  const edgeConstraintTable = new Map<string, string>();
  edgeConstraints.forEach(({ from, to, t, vehicleCode }) => {
    const key = `${from.x},${from.y},${to.x},${to.y},${t}`;
    edgeConstraintTable.set(key, vehicleCode);
  });

  while (open.length && iterations++ < MAX_ITERS) {
    const current = open.dequeue()!;
    const key = `${current.x},${current.y},${current.t}`;
    if (closed.has(key)) continue;
    closed.add(key);

    if (current.x === goal.x && current.y === goal.y) {
      const path: Node[] = [];
      const conflicts: Conflict[] = [];
      let temp: Node | undefined = current;
      while (temp) {
        path.unshift(temp);
        const parent: Node | undefined = temp.parent;
        if (parent) {
          const { x, y, t } = parent;
          for (const [dx, dy] of DIRS) {
            const nx = x + dx;
            const ny = y + dy;
            const nt = t + 1;
            if (nx === temp.x && ny === temp.y) continue;
            let conflictType: 'vertex' | 'edge' = 'vertex';
            const resolution: 'detour' | 'wait' = temp.x === x && temp.y === y ? 'wait' : 'detour';
            let conflictWithVehicleCode: string | null = null;

            if (nx < 0 || ny < 0 || nx >= grid[0].length || ny >= grid.length ||
                grid[ny][nx] === '6' || grid[ny][nx] === 'y') continue;

            const cellConstraints = constraintTable.get(`${nx},${ny}`);
            if (cellConstraints) {
              for (const entry of cellConstraints) {
                if (entry.t === nt) {
                  conflictWithVehicleCode = entry.vehicleCode;
                  break;
                }
              }
            }
            const edgeKey = `${nx},${ny},${current.x},${current.y},${nt}`;
            if (edgeConstraintTable.has(edgeKey)) {
              conflictType = 'edge';
              conflictWithVehicleCode = edgeConstraintTable.get(edgeKey)!;
            }
            if (conflictWithVehicleCode && heuristic({ x: nx, y: ny }, goal) < heuristic({ x: temp.x, y: temp.y }, goal)) {
              conflicts.push({
                coordinate: { x: nx, y: ny },
                resolution,
                t: nt,
                conflictType,
                vehicleCode: conflictWithVehicleCode,
              });
            }
          }
        }
        temp = parent;
      }
      return { path, conflicts };
    }

    for (const [dx, dy] of DIRS) {
      const nx = current.x + dx;
      const ny = current.y + dy;
      const nt = current.t + 1;

      if (nx < 0 || ny < 0 || nx >= grid[0].length || ny >= grid.length ||
          grid[ny][nx] === '6' || grid[ny][nx] === 'y') continue;

      const cellConstraints = constraintTable.get(`${nx},${ny}`);
      if (cellConstraints && Array.from(cellConstraints).some(entry => entry.t === nt)) continue;

      const edgeKey = `${nx},${ny},${current.x},${current.y},${nt}`;
      if (edgeConstraintTable.has(edgeKey)) continue;

      const nodeKey = `${nx},${ny},${nt}`;
      const newG = current.g + 1;
      if (bestG.has(nodeKey) && bestG.get(nodeKey)! <= newG) continue;
      bestG.set(nodeKey, newG);

      open.enqueue({
        x: nx, y: ny, t: nt, g: newG,
        f: newG + heuristic({ x: nx, y: ny }, goal),
        action: dx === 0 && dy === 0 ? 'stop' : 'move',
        parent: current,
      }, newG + heuristic({ x: nx, y: ny }, goal));
    }
  }
  return null;
}

function buildPathSequence(
  grid: string[][],
  vehicle: VehicleWithJob,
  constraints: Constraint[],
  edgeConstraints: EdgeConstraint[],
  startTime = 0,
): { path: Step[]; constraints: Constraint[]; edgeConstraints: EdgeConstraint[]; possibleConflicts: Conflict[][] } {
  let time = startTime;
  const sequence: Step[] = [];
  const possibleConflicts: Conflict[][] = [];
  let current = vehicle.start;

  for (const carton of vehicle.job.cartons) {
    const pickPos = getPickPos(carton);
    const result1 = aStar(grid, current, pickPos, constraints, time, 'move', edgeConstraints);
    if (!result1) throw new Error('No path to carton');

    const pickStep: Node = {
      ...pickPos, t: result1.path[result1.path.length - 1].t + 1,
      g: 0, f: 0, action: 'pick', parent: result1.path[result1.path.length - 1],
      pickPos: carton.coordinate,
    };
    result1.path.push(pickStep);

    result1.path.forEach((n, i, arr) => {
      constraints.push({ x: n.x, y: n.y, t: n.t, vehicleCode: vehicle.code });
      if (n.action === 'pick') constraints.push({ x: n.x, y: n.y, t: n.t + 1, vehicleCode: vehicle.code });
      if (i > 0) {
        edgeConstraints.push({ from: { x: arr[i - 1].x, y: arr[i - 1].y }, to: { x: n.x, y: n.y }, t: n.t, vehicleCode: vehicle.code });
        if (n.action === 'pick') {
          edgeConstraints.push({ from: { x: arr[i - 1].x, y: arr[i - 1].y }, to: { x: n.x, y: n.y }, t: n.t + 1, vehicleCode: vehicle.code });
        }
      }
    });
    sequence.push(...result1.path.map(n => ({ x: n.x, y: n.y, action: n.action, pickPos: n.pickPos })));
    possibleConflicts.push(result1.conflicts);

    time = pickStep.t + 1;
    current = pickPos;

    const result2 = aStar(grid, current, vehicle.drop, constraints, time, 'move', edgeConstraints);
    if (!result2) throw new Error('No path to drop');

    const dropStep: Node = {
      ...vehicle.drop, t: result2.path[result2.path.length - 1].t + 1,
      g: 0, f: 0, action: 'drop', parent: result2.path[result2.path.length - 1],
    };
    result2.path.push(dropStep);

    result2.path.forEach((n, i, arr) => {
      constraints.push({ x: n.x, y: n.y, t: n.t, vehicleCode: vehicle.code });
      if (i > 0) edgeConstraints.push({ from: { x: arr[i - 1].x, y: arr[i - 1].y }, to: { x: n.x, y: n.y }, t: n.t, vehicleCode: vehicle.code });
    });
    sequence.push(...result2.path.map(n => ({ x: n.x, y: n.y, action: n.action })));
    possibleConflicts.push(result2.conflicts);
    time = dropStep.t;
    current = vehicle.drop;
  }

  const result3 = aStar(grid, current, vehicle.start, constraints, time, 'move', edgeConstraints);
  if (result3) {
    result3.path.forEach((n, i, arr) => {
      constraints.push({ x: n.x, y: n.y, t: n.t, vehicleCode: vehicle.code });
      if (i > 0) edgeConstraints.push({ from: { x: arr[i - 1].x, y: arr[i - 1].y }, to: { x: n.x, y: n.y }, t: n.t, vehicleCode: vehicle.code });
    });
    sequence.push(...result3.path.map(n => ({ x: n.x, y: n.y, action: n.action })));
    possibleConflicts.push(result3.conflicts);
  }

  return { path: sequence, constraints, edgeConstraints, possibleConflicts };
}

function calculateMetrics(vehicles: VehicleWithJob[]) {
  let estimatedPickingTime = 0;
  let estimatedVehiclesStoppingTime = 0;
  let idleSteps = 0;
  let totalPathLength = 0;
  const pathLengths: number[] = [];

  for (const vehicle of vehicles) {
    if (!vehicle.path.length) continue;
    if (vehicle.path.length > estimatedPickingTime) estimatedPickingTime = vehicle.path.length;
    const vehicleIdleSteps = vehicle.path.filter(s => s.action === 'stop').length;
    idleSteps += vehicleIdleSteps;
    estimatedVehiclesStoppingTime += vehicleIdleSteps;
    const pathLength = vehicle.path.filter(s => s.action === 'move').length;
    totalPathLength += pathLength;
    pathLengths.push(pathLength);
  }

  return {
    estimatedPickingTime,
    estimatedVehiclesStoppingTime,
    idleSteps,
    totalPathLength,
    averagePathLength: pathLengths.length > 0 ? pathLengths.reduce((a, b) => a + b, 0) / pathLengths.length : 0,
  };
}

export function CA(grid: string[][], vehicles: VehicleWithJob[]) {
  const constraints: Constraint[] = [];
  const edgeConstraints: EdgeConstraint[] = [];

  for (const vehicle of vehicles) {
    const vIdx = vehicles.findIndex(v => v.code === vehicle.code);
    const waitSteps: Step[] = [];
    for (let w = 0; w < vIdx; w++) {
      waitSteps.push({ x: vehicle.start.x, y: vehicle.start.y, action: 'stop' });
    }
    const { path, possibleConflicts } = buildPathSequence(grid, vehicle, constraints, edgeConstraints, waitSteps.length);
    vehicle.path = [...waitSteps, ...path];
    vehicle.conflicts = possibleConflicts;
  }

  return { vehicles, metrics: calculateMetrics(vehicles) };
}
