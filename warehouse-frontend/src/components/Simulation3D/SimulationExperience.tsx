import { Suspense, useEffect, useMemo, useRef, useState } from 'react';
import * as THREE from 'three';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import {
  Environment, Line, OrbitControls, OrthographicCamera, PerspectiveCamera, useGLTF,
} from '@react-three/drei';
import { ChevronLeft, ChevronRight, Pause, Play, RotateCcw, SkipBack, SkipForward } from 'lucide-react';
import { useStore } from '../../store/useStore';
import type { Carton, LayoutData, Step, VehicleData, VehicleWithJob, XyCoordinate } from '../../types';
import { VEHICLE_SIM_STATUS_COLOR } from '../../types';
import { deriveSimStatus, isCarryingCarton } from '../../utils/simStatus';
import { ConflictPopup } from './ConflictPopup';
import { VehicleDetailDrawer } from './VehicleDetailDrawer';
import { OverviewToggle } from './OverviewToggle';
import { ForkliftMesh, type ForkliftHandle } from './ForkliftMesh';
import { useLiveProgressSync } from '../../hooks/useLiveProgressSync';

type Vec3 = [number, number, number];
type CameraDragMode = 'pan' | 'orbit';

const UNITY_Z_OFFSET = 10.5;
const RACK_HEIGHT = 3.15;
const RACK_WIDTH = 1.4;
const LEVEL_HEIGHTS = [0.38, 0.96, 1.54, 2.12, 2.7];
const CARTON_DIMENSIONS: Vec3 = [0.64, 0.32, 0.54];
const CARTON_COLOR = '#c08a4a';

// Mast carriage Y travel. Carriage base sits at ~0.18; raise up to ~1.2 at top.
const MAST_REST_Y = 0.18;
const MAST_CARRY_Y = 0.45;
const MAST_MAX_Y = 3.0;
// Local position of the fork carton anchor relative to vehicle origin (mast face
// is at z=0.3, fork pair extends to z≈0.52; carton sits on top of forks).
const FORK_ANCHOR_FORWARD = 0.55;
// Sub-step duration in seconds (matches UnitySimulationControls interval logic).
const STEP_DUR_PICK_DROP = 0.95;
const STEP_DUR_MOVE = 0.2;
const FORK_PATH_COLORS = ['#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#10b981', '#f97316'];

useGLTF.setDecoderPath('/draco/gltf/');

function gridToUnityWorld(pos: XyCoordinate): Vec3 {
  return [pos.x + 0.5, 0, pos.y + UNITY_Z_OFFSET];
}

function layoutSize(layout: LayoutData) {
  return {
    rows: layout.matrix.length,
    cols: layout.matrix[0]?.length ?? 0,
  };
}

function layoutCenter(layout: LayoutData) {
  const { rows, cols } = layoutSize(layout);
  return new THREE.Vector3(cols * 0.5, 0.25, rows * 0.5 + UNITY_Z_OFFSET);
}

function cartonCenterY(level: number) {
  const shelfIndex = THREE.MathUtils.clamp(Math.max(1, level) - 1, 0, LEVEL_HEIGHTS.length - 1);
  return LEVEL_HEIGHTS[shelfIndex] + CARTON_DIMENSIONS[1] * 0.5 + 0.08;
}

function useZoneCells(layout: LayoutData, value: string) {
  return useMemo(() => {
    const cells: XyCoordinate[] = [];
    layout.matrix.forEach((row, y) => {
      row.forEach((cell, x) => {
        if (cell.toLowerCase() === value) cells.push({ x, y });
      });
    });
    return cells;
  }, [layout, value]);
}

function useRackRows(layout: LayoutData) {
  return useMemo(() => {
    const rows = layout.matrix.length;
    const cols = layout.matrix[0]?.length ?? 0;
    const racks: { id: string; x: number; z: number; length: number }[] = [];

    for (let x = 0; x < cols - 1; x++) {
      let y = 0;
      while (y < rows) {
        const startsPair = layout.matrix[y]?.[x] === '6'
          && layout.matrix[y]?.[x + 1] === '6'
          && (x === 0 || layout.matrix[y]?.[x - 1] !== '6');

        if (!startsPair) {
          y++;
          continue;
        }

        const startY = y;
        while (y < rows && layout.matrix[y]?.[x] === '6' && layout.matrix[y]?.[x + 1] === '6') y++;
        const length = y - startY;
        if (length > 0) {
          racks.push({
            id: `${x}-${startY}-${length}`,
            x: x + 1,
            z: startY + length * 0.5 - 0.5 + UNITY_Z_OFFSET,
            length,
          });
        }
      }
    }

    return racks;
  }, [layout]);
}

function WarehouseFloor({ layout }: { layout: LayoutData }) {
  const { rows, cols } = layoutSize(layout);
  const center = layoutCenter(layout);
  const depotCells = useZoneCells(layout, 'x');
  const dropCells = useZoneCells(layout, 'y');

  return (
    <group>
      <mesh rotation={[-Math.PI / 2, 0, 0]} position={[center.x, -0.035, center.z]} receiveShadow>
        <planeGeometry args={[cols + 6, rows + 8]} />
        <meshStandardMaterial color="#c5bfb1" roughness={0.88} metalness={0.02} />
      </mesh>
      <gridHelper
        args={[Math.max(cols + 6, rows + 8), Math.max(cols + 6, rows + 8), '#8d8679', '#d7d1c4']}
        position={[center.x, -0.02, center.z]}
      />
      <mesh position={[center.x, 0.012, UNITY_Z_OFFSET - 1.1]} rotation={[-Math.PI / 2, 0, 0]}>
        <planeGeometry args={[cols + 2, 0.08]} />
        <meshStandardMaterial color="#d8c53b" emissive="#302800" roughness={0.58} />
      </mesh>
      <mesh position={[center.x, 0.012, rows + UNITY_Z_OFFSET + 1.1]} rotation={[-Math.PI / 2, 0, 0]}>
        <planeGeometry args={[cols + 2, 0.08]} />
        <meshStandardMaterial color="#d8c53b" emissive="#302800" roughness={0.58} />
      </mesh>
      {depotCells.map(cell => {
        const [x, , z] = gridToUnityWorld(cell);
        return (
          <mesh key={`depot-${cell.x}-${cell.y}`} position={[x, 0.015, z]} rotation={[-Math.PI / 2, 0, 0]}>
            <planeGeometry args={[0.92, 0.92]} />
            <meshStandardMaterial color="#33373a" roughness={0.72} metalness={0.05} />
          </mesh>
        );
      })}
      {dropCells.map(cell => {
        const [x, , z] = gridToUnityWorld(cell);
        return (
          <mesh key={`drop-${cell.x}-${cell.y}`} position={[x, 0.017, z]} rotation={[-Math.PI / 2, 0, 0]}>
            <planeGeometry args={[0.92, 0.92]} />
            <meshStandardMaterial color="#d7c65d" roughness={0.62} metalness={0.04} />
          </mesh>
        );
      })}
    </group>
  );
}

function WarehouseShell({ layout }: { layout: LayoutData }) {
  const { rows, cols } = layoutSize(layout);
  const center = layoutCenter(layout);

  return (
    <group>
      <mesh position={[center.x, 3.25, UNITY_Z_OFFSET - 3.2]} receiveShadow>
        <boxGeometry args={[cols + 8, 6.5, 0.28]} />
        <meshStandardMaterial color="#706d66" roughness={0.78} metalness={0.04} />
      </mesh>
      <mesh position={[cols + 3.6, 3.25, center.z]} receiveShadow>
        <boxGeometry args={[0.28, 6.5, rows + 8]} />
        <meshStandardMaterial color="#56524c" roughness={0.74} metalness={0.08} />
      </mesh>
      <mesh position={[-3.6, 3.25, center.z]} receiveShadow>
        <boxGeometry args={[0.22, 6.5, rows + 8]} />
        <meshStandardMaterial color="#56524c" roughness={0.74} metalness={0.08} />
      </mesh>
    </group>
  );
}

function RackRow({ x, z, length }: { x: number; z: number; length: number }) {
  const postZ = useMemo(() => {
    const count = Math.max(2, Math.ceil(length / 2) + 1);
    return Array.from({ length: count }, (_, i) => -length * 0.5 + (i * length) / (count - 1));
  }, [length]);

  return (
    <group position={[x, 0, z]}>
      {postZ.map((pz, index) => (
        <group key={index}>
          {[-RACK_WIDTH * 0.5, RACK_WIDTH * 0.5].map(px => (
            <mesh key={`${px}`} position={[px, RACK_HEIGHT * 0.5, pz]} castShadow receiveShadow>
              <boxGeometry args={[0.07, RACK_HEIGHT, 0.07]} />
              <meshStandardMaterial color="#171717" metalness={0.55} roughness={0.34} />
            </mesh>
          ))}
        </group>
      ))}
      {LEVEL_HEIGHTS.map((height, level) => (
        <group key={height}>
          {[-RACK_WIDTH * 0.52, RACK_WIDTH * 0.52].map(px => (
            <mesh key={`${px}`} position={[px, height, 0]} castShadow receiveShadow>
              <boxGeometry args={[0.08, 0.08, length]} />
              <meshStandardMaterial color="#1b1b1b" metalness={0.58} roughness={0.32} />
            </mesh>
          ))}
          <mesh position={[0, height - 0.05, 0]} castShadow receiveShadow>
            <boxGeometry args={[RACK_WIDTH, 0.045, length]} />
            <meshStandardMaterial color={level % 2 === 0 ? '#7f6b4d' : '#6e5a41'} roughness={0.66} metalness={0.04} />
          </mesh>
        </group>
      ))}
    </group>
  );
}

function LayoutRacks({ layout }: { layout: LayoutData }) {
  const racks = useRackRows(layout);
  return (
    <group>
      {racks.map(rack => (
        <RackRow key={rack.id} x={rack.x} z={rack.z} length={rack.length} />
      ))}
    </group>
  );
}

function pickedCellKeys(paths: VehicleWithJob[], currentStep: number) {
  const hidden = new Set<string>();
  for (const vehicle of paths) {
    let pickIdx = 0;
    for (let i = 0; i <= Math.min(currentStep, vehicle.path.length - 1); i++) {
      const step = vehicle.path[i];
      if (step?.action === 'pick' && step.pickPos) {
        // Prefer z from pickPos (frontend algos); fall back to job carton z (backend).
        const carton = vehicle.job.cartons[pickIdx];
        const z = step.pickPos.z ?? carton?.coordinate.z ?? '';
        hidden.add(`${step.pickPos.x}:${step.pickPos.y}:${z}`);
        pickIdx++;
      }
    }
  }
  return hidden;
}

interface DropEvent {
  vehicleCode: string;
  stepIdx: number;
  x: number;
  y: number;
  stackIdx: number; // stable slot within target drop cell
}

/**
 * Walk every vehicle path once in step-order, assigning a stable stack slot per
 * drop cell. Stable across renders — drop at step N always gets the same
 * stackIdx regardless of currentStep, so animation and final stack agree on the
 * landing position.
 */
function buildDropEvents(paths: VehicleWithJob[]): DropEvent[] {
  const all: DropEvent[] = [];
  for (const v of paths) {
    for (let i = 0; i < v.path.length; i++) {
      const s = v.path[i];
      if (s.action === 'drop') {
        all.push({ vehicleCode: v.code, stepIdx: i, x: s.x, y: s.y, stackIdx: 0 });
      }
    }
  }
  all.sort((a, b) => a.stepIdx - b.stepIdx || a.vehicleCode.localeCompare(b.vehicleCode));
  const perCell = new Map<string, number>();
  for (const e of all) {
    const key = `${e.x}:${e.y}`;
    e.stackIdx = perCell.get(key) ?? 0;
    perCell.set(key, e.stackIdx + 1);
  }
  return all;
}

/**
 * World-space position of one slot in a drop-zone stack. Layout: 3-wide column
 * grid, multiple vertical levels.
 */
function dropStackWorld(event: DropEvent): THREE.Vector3 {
  const [wx, , wz] = gridToUnityWorld({ x: event.x, y: event.y });
  const i = event.stackIdx;
  const col = (i % 3) - 1;
  const subRow = Math.floor((i % 9) / 3) - 1;
  const level = Math.floor(i / 9);
  return new THREE.Vector3(
    wx + col * 0.22,
    CARTON_DIMENSIONS[1] * 0.5 + 0.01 + level * CARTON_DIMENSIONS[1],
    wz + subRow * 0.22,
  );
}

function StyledCarton({ carton }: { carton: Carton }) {
  const level = Math.max(1, carton.cellLevel || carton.coordinate.z || 1);
  const [x, , z] = gridToUnityWorld({ x: carton.coordinate.x, y: carton.coordinate.y });
  const y = cartonCenterY(level);

  return (
    <group position={[x, y, z]}>
      <mesh castShadow receiveShadow>
        <boxGeometry args={CARTON_DIMENSIONS} />
        <meshStandardMaterial color={CARTON_COLOR} roughness={0.78} metalness={0.02} />
      </mesh>
      <mesh position={[0, 0.02, -0.272]}>
        <planeGeometry args={[0.22, 0.12]} />
        <meshStandardMaterial color="#e7e4db" roughness={0.5} />
      </mesh>
      <mesh position={[0, CARTON_DIMENSIONS[1] * 0.5 + 0.006, 0]}>
        <boxGeometry args={[CARTON_DIMENSIONS[0] + 0.01, 0.012, 0.08]} />
        <meshStandardMaterial color="#8b6d45" roughness={0.8} />
      </mesh>
    </group>
  );
}

function LayoutCartons() {
  const cartons = useStore(s => s.cartons);
  const paths = useStore(s => s.simulationPaths);
  const currentStep = useStore(s => s.currentStep);

  const hidden = useMemo(() => pickedCellKeys(paths, currentStep), [paths, currentStep]);
  const visible = useMemo(
    () => cartons.filter(carton => !hidden.has(`${carton.coordinate.x}:${carton.coordinate.y}:${carton.coordinate.z}`)),
    [cartons, hidden],
  );

  return (
    <group>
      {visible.map((carton) => (
        <StyledCarton key={carton.id} carton={carton} />
      ))}
    </group>
  );
}

// Stacked dropped cartons at drop zone (feature 9). Cartons land at the actual
// vehicle drop cell with a stable stack slot. Skips drops still mid-animation.
function DropZoneStacks() {
  const paths = useStore((s) => s.simulationPaths);
  const currentStep = useStore((s) => s.currentStep);
  const events = useMemo(() => buildDropEvents(paths), [paths]);
  // A drop at step N is "settled" once currentStep > N (the next step has begun).
  const settled = events.filter((e) => e.stepIdx < currentStep);
  if (settled.length === 0) return null;

  return (
    <group>
      {settled.map((e) => {
        const pos = dropStackWorld(e);
        return (
          <mesh
            key={`${e.vehicleCode}-${e.stepIdx}`}
            position={[pos.x, pos.y, pos.z]}
            castShadow
          >
            <boxGeometry args={CARTON_DIMENSIONS} />
            <meshStandardMaterial color={CARTON_COLOR} roughness={0.78} />
          </mesh>
        );
      })}
    </group>
  );
}

/**
 * Build a smooth Catmull-Rom curve through every step's world position.
 * Feature 7. Falls back to per-step lerp if curve cannot be built.
 */
function usePathCurve(path: Step[] | undefined): THREE.CatmullRomCurve3 | null {
  return useMemo(() => {
    if (!path || path.length < 2) return null;
    const points = path.map((s) => new THREE.Vector3(...gridToUnityWorld({ x: s.x, y: s.y })));
    const curve = new THREE.CatmullRomCurve3(points, false, 'catmullrom', 0.15);
    return curve;
  }, [path]);
}

function ForkliftInstance({
  start,
  path,
  currentStep,
  cartons,
  colorIdx,
  dropEvents,
}: {
  start: Vec3;
  path?: VehicleWithJob;
  currentStep: number;
  cartons: Carton[];
  colorIdx: number;
  dropEvents: DropEvent[];
}) {
  const root = useRef<THREE.Group>(null);
  const forkliftRef = useRef<ForkliftHandle>(null);
  const transitCartonRef = useRef<THREE.Mesh>(null);
  const stepStartRef = useRef(0);
  const prevStepRef = useRef<number>(-1);
  const mastStartRef = useRef(MAST_REST_Y);
  const setSelectedVehicleDetail = useStore((s) => s.setSelectedVehicleDetail);

  const steps = path?.path ?? [];
  const curve = usePathCurve(steps);
  const clampedStep = Math.min(currentStep, Math.max(steps.length - 1, 0));
  const stepHere = steps[clampedStep];

  const carrying = path ? isCarryingCarton(path, clampedStep) : false;
  const pickingCarton = stepHere?.action === 'pick' && stepHere.pickPos
    ? cartons.find(carton =>
        carton.coordinate.x === stepHere.pickPos?.x &&
        carton.coordinate.y === stepHere.pickPos?.y &&
        (stepHere.pickPos?.z == null || carton.coordinate.z === stepHere.pickPos.z))
    : null;
  const pickLevel = Math.max(1, pickingCarton?.cellLevel || pickingCarton?.coordinate.z || 1);
  const isPicking = stepHere?.action === 'pick' && !!stepHere?.pickPos;
  const isDropping = stepHere?.action === 'drop';

  // Drop event for the current step (if this vehicle is dropping right now).
  const activeDropEvent = useMemo<DropEvent | undefined>(() => {
    if (!path || !isDropping) return undefined;
    return dropEvents.find((e) => e.vehicleCode === path.code && e.stepIdx === clampedStep);
  }, [dropEvents, path, clampedStep, isDropping]);

  // Offset between mastCarriage.position.y and carton center on fork.
  const forkCartonOffset = CARTON_DIMENSIONS[1] * 0.5 + 0.04;

  // Mast carriage target Y. During PICK: lift so fork aligns with shelf level.
  // During carry/drop: stay at carry Y. Otherwise: rest.
  const mastTargetY = (() => {
    if (isPicking) {
      const target = cartonCenterY(pickLevel) - forkCartonOffset;
      return THREE.MathUtils.clamp(target, MAST_REST_Y, MAST_MAX_Y);
    }
    if (carrying || isDropping) return MAST_CARRY_Y;
    return MAST_REST_Y;
  })();

  const status = path ? deriveSimStatus(path, clampedStep) : 'idle';
  const statusColor = VEHICLE_SIM_STATUS_COLOR[status];

  useFrame((state, delta) => {
    if (!root.current) return;
    const handle = forkliftRef.current;

      if (clampedStep !== prevStepRef.current) {
      stepStartRef.current = state.clock.elapsedTime;
      mastStartRef.current = handle?.mastCarriage?.position.y ?? MAST_REST_Y;
      prevStepRef.current = clampedStep;
    }
    const playbackSpeed = useStore.getState().speed || 1;
    const stepDur = (isPicking || isDropping ? STEP_DUR_PICK_DROP : STEP_DUR_MOVE) / playbackSpeed;
    const stepT = THREE.MathUtils.clamp((state.clock.elapsedTime - stepStartRef.current) / stepDur, 0, 1);

      let targetPos: THREE.Vector3;
    if (path && curve && steps.length > 1) {
      const t = THREE.MathUtils.clamp(clampedStep / Math.max(steps.length - 1, 1), 0, 1);
      targetPos = curve.getPoint(t);
    } else {
      targetPos = new THREE.Vector3(...(stepHere
        ? gridToUnityWorld({ x: stepHere.x, y: stepHere.y })
        : start));
    }

    const diff = targetPos.clone().sub(root.current.position);
    const travelSpeed = diff.length();
    if (travelSpeed > 0.0001) {
      root.current.position.addScaledVector(diff, Math.min(1, delta * 5));
    }

      if (isPicking && stepHere?.pickPos) {
      const shelfTarget = new THREE.Vector3(...gridToUnityWorld(stepHere.pickPos));
      const shelfDiff = shelfTarget.sub(root.current.position);
      const desired = Math.atan2(shelfDiff.x, shelfDiff.z);
      root.current.rotation.y = THREE.MathUtils.lerp(root.current.rotation.y, desired, Math.min(1, delta * 7));
    } else if (travelSpeed > 0.0001) {
      const desired = Math.atan2(diff.x, diff.z);
      root.current.rotation.y = THREE.MathUtils.lerp(root.current.rotation.y, desired, Math.min(1, delta * 7));
    }

    // Ensure root world matrix is current before reading fork world position.
    root.current.updateMatrixWorld(true);

      if (handle?.mastCarriage) {
      if (isPicking) {
        // Drive mast directly from stepT — rise during 0→0.45, hold at target after.
        const liftT = THREE.MathUtils.clamp(stepT / 0.45, 0, 1);
        const eased = liftT * liftT * (3 - 2 * liftT);
        handle.mastCarriage.position.y = THREE.MathUtils.lerp(mastStartRef.current, mastTargetY, eased);
      } else {
        handle.mastCarriage.position.y = THREE.MathUtils.lerp(
          handle.mastCarriage.position.y, mastTargetY, Math.min(1, delta * 4.5),
        );
      }
    }

      if (handle?.body) {
      const bounce = travelSpeed > 0.0001 ? Math.sin(state.clock.elapsedTime * 14) * 0.012 : 0;
      handle.body.position.y = THREE.MathUtils.lerp(
        handle.body.position.y, bounce, Math.min(1, delta * 8),
      );
    }

      const carton = transitCartonRef.current;
    if (carton) {
      // Compute fork-anchor world position from vehicle root + current mast Y.
      const forkLocal = new THREE.Vector3(
        0,
        (handle?.mastCarriage?.position.y ?? mastTargetY) + forkCartonOffset,
        FORK_ANCHOR_FORWARD,
      );
      const forkWorld = forkLocal.clone().applyMatrix4(root.current.matrixWorld);

      if (isPicking && stepHere?.pickPos) {
        // Mast rises to shelf height (stepT 0→0.45). Transit carton stays
        // at shelf position so the hidden shelf slot looks filled. Then
        // transfer to fork (0.5→0.8) — arm grabs carton and slides it on.
        const shelfWorld = new THREE.Vector3(...gridToUnityWorld(stepHere.pickPos));
        shelfWorld.y = cartonCenterY(pickLevel);
        if (stepT < 0.5) {
          carton.position.copy(shelfWorld);
        } else {
          const grabPhase = THREE.MathUtils.clamp((stepT - 0.5) / 0.3, 0, 1);
          carton.position.lerpVectors(shelfWorld, forkWorld, grabPhase);
        }
        carton.visible = true;
      } else if (isDropping && activeDropEvent) {
        // Carton starts on fork, ends in drop stack slot.
        const floorWorld = dropStackWorld(activeDropEvent);
        const phase = THREE.MathUtils.clamp(stepT, 0, 1);
        carton.position.lerpVectors(forkWorld, floorWorld, phase);
        carton.visible = true;
      } else if (carrying) {
        // Steady carry — carton rides on fork.
        carton.position.copy(forkWorld);
        carton.visible = true;
      } else {
        carton.visible = false;
      }
    }
  });

  const handleClick = (e: React.MouseEvent) => {
    if (!path) return;
    e.stopPropagation();
    setSelectedVehicleDetail(path.code);
  };

  return (
    <>
      <group ref={root} position={start} onClick={handleClick}>
        <ForkliftMesh ref={forkliftRef} />
        {/* Status disc (feature 8) */}
        <mesh position={[0, 0.04, 0]} rotation={[-Math.PI / 2, 0, 0]}>
          <ringGeometry args={[0.4, 0.55, 32]} />
          <meshBasicMaterial color={statusColor} transparent opacity={0.85} side={THREE.DoubleSide} />
        </mesh>
        {/* Vehicle label tag above cabin */}
        <mesh position={[0, 1.32, -0.16]}>
          <planeGeometry args={[0.66, 0.13]} />
          <meshBasicMaterial
            color={FORK_PATH_COLORS[colorIdx % FORK_PATH_COLORS.length]}
            transparent
            opacity={0.85}
          />
        </mesh>
      </group>
      {/* World-space carton — visible during pick/carry/drop transitions. */}
      <mesh ref={transitCartonRef} castShadow visible={false}>
        <boxGeometry args={CARTON_DIMENSIONS} />
        <meshStandardMaterial color={CARTON_COLOR} roughness={0.76} />
      </mesh>
    </>
  );
}

function fallbackVehicles(layout: LayoutData) {
  const result: { code: string; start: Vec3; path?: VehicleWithJob; index: number }[] = [];
  const depotCells: XyCoordinate[] = [];
  layout.matrix.forEach((row, y) => row.forEach((cell, x) => {
    if (cell.toLowerCase() === 'x') depotCells.push({ x, y });
  }));
  const starts = depotCells.length > 0 ? depotCells : [layout.vehicleStartPos];
  for (let i = 0; i < Math.min(8, starts.length); i++) {
    result.push({ code: `Forklift ${i}`, start: gridToUnityWorld(starts[i]), index: i });
  }
  return result;
}

function UnityRobots({ layout }: { layout: LayoutData }) {
  const vehicles = useStore(s => s.vehicles);
  const paths = useStore(s => s.simulationPaths);
  const currentStep = useStore(s => s.currentStep);
  const cartons = useStore(s => s.cartons);

  const robots = useMemo(() => {
    if (vehicles.length > 0) {
      const pathByCode = new Map(paths.map(p => [p.code, p]));
      return vehicles.slice(0, 8).map((vehicle: VehicleData, index) => ({
        code: vehicle.code,
        start: gridToUnityWorld(vehicle.startPos),
        path: pathByCode.get(vehicle.code),
        index,
      }));
    }
    if (paths.length > 0) {
      return paths.slice(0, 8).map((path, index) => ({
        code: path.code,
        start: gridToUnityWorld(path.start),
        path,
        index,
      }));
    }
    return fallbackVehicles(layout);
  }, [layout, paths, vehicles]);

  // Stable list of drop events (independent of currentStep) shared by all
  // forklift instances; per-frame they query their own active drop event.
  const dropEvents = useMemo(() => buildDropEvents(paths), [paths]);

  return (
    <group>
      {robots.map((robot) => (
        <ForkliftInstance
          key={robot.code}
          start={robot.start}
          path={robot.path}
          currentStep={currentStep}
          cartons={cartons}
          colorIdx={robot.index}
          dropEvents={dropEvents}
        />
      ))}
    </group>
  );
}

/**
 * Path lines + clickable conflict markers (features 2 + 6).
 */
function PathOverlay() {
  const paths = useStore((s) => s.simulationPaths);
  const showAllPaths = useStore((s) => s.showAllPaths);
  const selectedVehiclePath = useStore((s) => s.selectedVehiclePath);
  const currentStep = useStore((s) => s.currentStep);
  const topDown = useStore((s) => s.topDownMode);
  const setSelectedConflict = useStore((s) => s.setSelectedConflict);

  const visiblePaths = useMemo(() => {
    // In top-down mode, always show all paths regardless of toggle.
    if (paths.length === 0) return [];
    if (topDown || showAllPaths) return paths;
    if (selectedVehiclePath) return paths.filter((v) => v.code === selectedVehiclePath);
    return [];
  }, [paths, topDown, showAllPaths, selectedVehiclePath]);

  if (visiblePaths.length === 0) return null;

  return (
    <group>
      {visiblePaths.map((v, i) => {
        const color = FORK_PATH_COLORS[i % FORK_PATH_COLORS.length];
        const points = v.path
          .slice(0, currentStep + 1)
          .filter((s) => s.action === 'move' || s.action === 'stop')
          .map((s) => new THREE.Vector3(...gridToUnityWorld({ x: s.x, y: s.y })));
        const conflicts = (v.conflicts ?? []).flat();
        return (
          <group key={v.code}>
            {points.length >= 2 && (
              <Line points={points.map((p) => [p.x, 0.18, p.z]) as [number, number, number][]} color={color} lineWidth={2} />
            )}
            {conflicts.map((c, idx) => {
              const [cx, , cz] = gridToUnityWorld(c.coordinate);
              return (
                <mesh
                  key={`${v.code}-conflict-${idx}`}
                  position={[cx, 0.6, cz]}
                  onClick={(e) => {
                    e.stopPropagation();
                    setSelectedConflict({ ...c, vehicleCode: v.code });
                  }}
                >
                  <sphereGeometry args={[0.22, 16, 16]} />
                  <meshStandardMaterial
                    color="#ff4f4f"
                    emissive="#ff1f1f"
                    emissiveIntensity={0.7}
                  />
                </mesh>
              );
            })}
          </group>
        );
      })}
    </group>
  );
}

function UnityCameraRig({ layout, dragMode }: { layout: LayoutData; dragMode: CameraDragMode }) {
  const { camera } = useThree();
  const controls = useRef<React.ElementRef<typeof OrbitControls>>(null);
  const { rows, cols } = layoutSize(layout);
  const center = useMemo(() => layoutCenter(layout), [layout]);
  const maxDim = Math.max(cols, rows);
  const followCode = useStore((s) => s.followVehicle);
  const paths = useStore((s) => s.simulationPaths);
  const currentStep = useStore((s) => s.currentStep);

  useEffect(() => {
    const applyView = (key = '1') => {
      if (key === '2') camera.position.set(cols * 0.85, Math.max(9, rows * 0.32), UNITY_Z_OFFSET + rows * 0.18);
      else if (key === '3') camera.position.set(cols * 0.5, Math.max(24, maxDim * 0.62), UNITY_Z_OFFSET + rows * 0.5);
      else if (key === '4') camera.position.set(cols * 0.42, 9.5, UNITY_Z_OFFSET + 5);
      else camera.position.set(cols * 0.58, Math.max(22, maxDim * 0.42), UNITY_Z_OFFSET + rows * 0.72);

      camera.lookAt(center);
      if (camera instanceof THREE.PerspectiveCamera) {
        camera.fov = 41.1;
        camera.near = 0.1;
        camera.far = Math.max(250, maxDim * 5);
        camera.updateProjectionMatrix();
      }
      controls.current?.target.copy(center);
      controls.current?.update();
    };

    applyView();
    const onKeyDown = (event: KeyboardEvent) => {
      if (['1', '2', '3', '4'].includes(event.key)) applyView(event.key);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [camera, center, cols, maxDim, rows]);

  // Follow-vehicle camera (feature 5): lerp OrbitControls target toward followed vehicle.
  useFrame((_, delta) => {
    if (!followCode || !controls.current) return;
    const v = paths.find((p) => p.code === followCode);
    if (!v) return;
    const idx = Math.min(currentStep, v.path.length - 1);
    const here = v.path[idx];
    if (!here) return;
    const target = new THREE.Vector3(...gridToUnityWorld({ x: here.x, y: here.y }));
    controls.current.target.lerp(target, Math.min(1, delta * 3));
    // Pull camera toward an over-the-shoulder offset.
    const camOffset = new THREE.Vector3(0, 8, 8);
    const wantedCam = target.clone().add(camOffset);
    camera.position.lerp(wantedCam, Math.min(1, delta * 2));
    controls.current.update();
  });

  return (
    <OrbitControls
      ref={controls}
      target={center.toArray()}
      enableDamping
      enablePan
      screenSpacePanning
      dampingFactor={0.08}
      minDistance={8}
      maxDistance={Math.max(34, maxDim * 1.08)}
      maxPolarAngle={Math.PI * 0.49}
      minPolarAngle={0.12}
      mouseButtons={{
        LEFT: dragMode === 'pan' ? THREE.MOUSE.PAN : THREE.MOUSE.ROTATE,
        MIDDLE: THREE.MOUSE.DOLLY,
        RIGHT: dragMode === 'pan' ? THREE.MOUSE.ROTATE : THREE.MOUSE.PAN,
      }}
      touches={{ ONE: dragMode === 'pan' ? THREE.TOUCH.PAN : THREE.TOUCH.ROTATE, TWO: THREE.TOUCH.DOLLY_ROTATE }}
      panSpeed={0.72}
      zoomSpeed={0.72}
    />
  );
}

function TopDownCamera({ layout }: { layout: LayoutData }) {
  const { rows, cols } = layoutSize(layout);
  const center = layoutCenter(layout);
  const maxDim = Math.max(cols, rows);

  return (
    <OrthographicCamera
      makeDefault
      position={[center.x, Math.max(40, maxDim * 1.4), center.z]}
      zoom={Math.max(10, 360 / maxDim)}
      near={1}
      far={500}
      onUpdate={(self) => {
        self.lookAt(center);
        self.updateProjectionMatrix();
      }}
    />
  );
}

function UnityLighting({ layout }: { layout: LayoutData }) {
  const { rows, cols } = layoutSize(layout);
  const center = layoutCenter(layout);
  const lightRows = Math.max(2, Math.ceil(rows / 18));
  const lightCols = Math.max(3, Math.ceil(cols / 24));

  return (
    <>
      <ambientLight intensity={0.46} />
      <hemisphereLight args={['#f4f6ff', '#8c8274', 0.34]} />
      <directionalLight
        color="#fff4d5"
        position={[center.x, Math.max(28, Math.max(cols, rows) * 0.45), center.z - 12]}
        intensity={2.35}
        castShadow
        shadow-mapSize-width={2048}
        shadow-mapSize-height={2048}
        shadow-camera-left={-8}
        shadow-camera-right={cols + 8}
        shadow-camera-top={rows + UNITY_Z_OFFSET + 8}
        shadow-camera-bottom={UNITY_Z_OFFSET - 8}
      />
      {Array.from({ length: lightRows * lightCols }, (_, index) => {
        const col = index % lightCols;
        const row = Math.floor(index / lightCols);
        return (
          <pointLight
            key={index}
            color="#fff1ca"
            intensity={12}
            distance={11}
            decay={2}
            position={[((col + 1) / (lightCols + 1)) * cols, 5.6, UNITY_Z_OFFSET + ((row + 1) / (lightRows + 1)) * rows]}
          />
        );
      })}
      <Environment preset="warehouse" background={false} />
    </>
  );
}

function UnityWarehouse({ layout, dragMode }: { layout: LayoutData; dragMode: CameraDragMode }) {
  const topDown = useStore((s) => s.topDownMode);
  return (
    <>
      {topDown ? <TopDownCamera layout={layout} /> : <UnityCameraRig layout={layout} dragMode={dragMode} />}
      <UnityLighting layout={layout} />
      <WarehouseShell layout={layout} />
      <WarehouseFloor layout={layout} />
      <LayoutRacks layout={layout} />
      <LayoutCartons />
      <DropZoneStacks />
      <PathOverlay />
      <UnityRobots layout={layout} />
    </>
  );
}

function CameraModePanel({
  dragMode,
  setDragMode,
}: {
  dragMode: CameraDragMode;
  setDragMode: (mode: CameraDragMode) => void;
}) {
  return (
    <div className="absolute right-5 top-5 z-20 flex border border-[#8d5d00] bg-black/90 text-xs font-semibold tracking-wide text-[#d7c65d]">
      {(['pan', 'orbit'] as CameraDragMode[]).map(mode => (
        <button
          key={mode}
          type="button"
          onClick={() => setDragMode(mode)}
          className={`px-3 py-2 uppercase ${dragMode === mode ? 'bg-[#d7c65d] text-black' : 'bg-black text-[#d7c65d] hover:bg-[#1e1606]'}`}
          title={mode === 'pan' ? 'Left drag pans layout' : 'Left drag changes viewing angle'}
        >
          {mode}
        </button>
      ))}
    </div>
  );
}

function LoadingFallback() {
  return (
    <div className="absolute inset-0 flex items-center justify-center bg-black text-sm font-semibold tracking-wide text-[#d7c65d]">
      LOADING WAREHOUSE SCENE
    </div>
  );
}

function UnitySimulationControls() {
  const {
    simulationPaths,
    isPlaying,
    setIsPlaying,
    speed,
    setSpeed,
    currentStep,
    setCurrentStep,
    totalSteps,
    selectedAlgorithm,
    resetSimulation,
  } = useStore();
  const intervalRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    if (isPlaying && currentStep < totalSteps - 1) {
      const hasPickAction = simulationPaths.some(vehicle => vehicle.path[Math.min(currentStep, vehicle.path.length - 1)]?.action === 'pick');
      intervalRef.current = setInterval(() => {
        const state = useStore.getState();
        state.setCurrentStep(Math.min(state.currentStep + 1, totalSteps - 1));
        if (state.currentStep >= totalSteps - 1) state.setIsPlaying(false);
      }, (hasPickAction ? 950 : 200) / speed);
    } else if (intervalRef.current) {
      clearInterval(intervalRef.current);
      intervalRef.current = null;
    }
    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current);
    };
  }, [currentStep, isPlaying, simulationPaths, speed, totalSteps]);

  if (simulationPaths.length === 0) return null;

  const progress = totalSteps > 1 ? (currentStep / (totalSteps - 1)) * 100 : 0;
  const buttonClass = 'flex h-8 w-8 items-center justify-center border border-[#8d5d00] bg-black text-[#d7c65d] hover:bg-[#1e1606]';

  return (
    <div className="absolute bottom-5 right-5 z-20 w-[336px] border border-[#8d5d00] bg-black/90 text-[#dfded8] shadow-[0_0_26px_rgba(0,0,0,0.55)]">
      <div className="flex items-center justify-between border-b border-[#8d5d00] px-3 py-2 text-xs">
        <span className="font-semibold tracking-wide text-[#d7c65d]">{selectedAlgorithm?.toUpperCase() ?? 'MAPF'} SIMULATION</span>
        <span className="font-mono text-[#d7c65d]">{currentStep + 1}/{totalSteps}</span>
      </div>
      <div className="px-3 py-3">
        <div
          className="h-2 w-full cursor-pointer border border-[#8d5d00] bg-[#17130b]"
          onClick={(event) => {
            const rect = event.currentTarget.getBoundingClientRect();
            const pct = (event.clientX - rect.left) / rect.width;
            setCurrentStep(Math.floor(pct * Math.max(totalSteps - 1, 0)));
          }}
        >
          <div className="h-full bg-[#d7c65d]" style={{ width: `${progress}%` }} />
        </div>
        <div className="mt-3 flex flex-col gap-2">
          <div className="flex justify-center gap-1">
            <button onClick={resetSimulation} className={buttonClass} title="Reset"><RotateCcw size={15} /></button>
            <button onClick={() => setCurrentStep(0)} className={buttonClass} title="Start"><SkipBack size={15} /></button>
            <button onClick={() => setCurrentStep(Math.max(0, currentStep - 1))} className={buttonClass} title="Previous"><ChevronLeft size={15} /></button>
            <button onClick={() => setIsPlaying(!isPlaying)} className="flex h-8 w-10 items-center justify-center border border-[#d7c65d] bg-[#d7c65d] text-black" title="Play">
              {isPlaying ? <Pause size={16} /> : <Play size={16} />}
            </button>
            <button onClick={() => setCurrentStep(Math.min(totalSteps - 1, currentStep + 1))} className={buttonClass} title="Next"><ChevronRight size={15} /></button>
            <button onClick={() => setCurrentStep(Math.max(0, totalSteps - 1))} className={buttonClass} title="End"><SkipForward size={15} /></button>
          </div>
          <div className="flex justify-center border border-[#8d5d00] text-[11px] self-center">
            {[0.5, 1, 2, 4].map((value) => (
              <button
                key={value}
                onClick={() => setSpeed(value)}
                className={`px-3 py-1 ${speed === value ? 'bg-[#d7c65d] text-black' : 'bg-black text-[#d7c65d]'}`}
              >
                {value}x
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

function UnityStatusPanel({ layout }: { layout: LayoutData }) {
  const vehicles = useStore(s => s.vehicles);
  const cartons = useStore(s => s.cartons);
  const apiStatus = useStore(s => s.apiStatus);
  const selectedAlgorithm = useStore(s => s.selectedAlgorithm);
  const isLive = useStore(s => s.isLiveExecution);
  const syncedPicks = useStore(s => s.syncedPicks);
  const syncedFinishes = useStore(s => s.syncedFinishes);
  const paths = useStore(s => s.simulationPaths);
  const rows = layout.matrix.length;
  const cols = layout.matrix[0]?.length ?? 0;

  const totalCartons = paths.reduce((sum, v) => sum + v.job.cartons.length, 0);
  const totalVehiclesWithJobs = paths.length;

  return (
    <div className="absolute left-5 top-5 z-20 w-[286px] border border-[#8d5d00] bg-black/90 text-[#dfded8] shadow-[0_0_26px_rgba(0,0,0,0.55)]">
      <div className="border-b border-[#8d5d00] px-3 py-2 text-sm font-semibold tracking-wide text-[#d7c65d]">
        WAREHOUSE SIMULATION
      </div>
      <div className="grid grid-cols-2 gap-x-4 gap-y-2 px-3 py-3 text-xs">
        <span className="text-[#a8a59d]">Grid</span><span className="text-right font-mono">{cols}x{rows}</span>
        <span className="text-[#a8a59d]">Forklift</span><span className="text-right font-mono">{vehicles.length || Math.min(8, layout.vehicleAreaWidth * layout.vehicleAreaHeight)}</span>
        <span className="text-[#a8a59d]">Carton data</span><span className="text-right font-mono">{cartons.length}</span>
        <span className="text-[#a8a59d]">Method</span><span className="text-right font-mono">{selectedAlgorithm?.toUpperCase() ?? 'NONE'}</span>
        <span className="text-[#a8a59d]">API</span><span className="text-right font-mono text-[#d7c65d]">{apiStatus.toUpperCase()}</span>
        {isLive && (
          <>
            <span className="text-[#a8a59d]">Mode</span>
            <span className="text-right font-mono text-green-400">LIVE</span>
            <span className="text-[#a8a59d]">Picked</span>
            <span className="text-right font-mono">{syncedPicks.size}/{totalCartons}</span>
            <span className="text-[#a8a59d]">Finished</span>
            <span className="text-right font-mono">{syncedFinishes.size}/{totalVehiclesWithJobs}</span>
          </>
        )}
      </div>
    </div>
  );
}

function StatusLegend() {
  return (
    <div className="absolute bottom-5 left-1/2 z-20 flex -translate-x-1/2 gap-3 border border-[#8d5d00] bg-black/90 px-3 py-2 text-[10px] font-mono uppercase tracking-wider text-[#dfded8]">
      {Object.entries(VEHICLE_SIM_STATUS_COLOR).map(([k, v]) => (
        <span key={k} className="flex items-center gap-1.5">
          <span className="inline-block h-2 w-2 rounded-full" style={{ background: v }} />
          {k.replace(/_/g, ' ')}
        </span>
      ))}
    </div>
  );
}

function NoWarehouseLoaded() {
  return (
    <div className="absolute inset-0 flex items-center justify-center bg-black text-[#d7c65d]">
      <div className="border border-[#8d5d00] bg-black px-8 py-5 text-center">
        <div className="text-sm font-semibold tracking-wide">NO WAREHOUSE LOADED</div>
      </div>
    </div>
  );
}

export function SimulationExperience() {
  const layout = useStore(s => s.layout);
  const graphicsQuality = useStore(s => s.graphicsQuality);
  const [dragMode, setDragMode] = useState<CameraDragMode>('pan');

  useLiveProgressSync();

  if (!layout) return <NoWarehouseLoaded />;

  const dpr = graphicsQuality === 'low' ? 1 : graphicsQuality === 'medium' ? 1.5 : Math.min(window.devicePixelRatio, 2);

  return (
    <div className="absolute inset-0 bg-black">
      <Canvas shadows gl={{ antialias: true, alpha: false }} dpr={dpr} style={{ background: '#0b0b0a' }}>
        <PerspectiveCamera makeDefault fov={41.1} near={0.1} far={500} />
        <Suspense fallback={null}>
          <UnityWarehouse layout={layout} dragMode={dragMode} />
        </Suspense>
      </Canvas>
      <Suspense fallback={<LoadingFallback />}>
        <UnityStatusPanel layout={layout} />
        <CameraModePanel dragMode={dragMode} setDragMode={setDragMode} />
        <OverviewToggle />
        <UnitySimulationControls />
        <VehicleDetailDrawer />
        <ConflictPopup />
        <StatusLegend />
      </Suspense>
    </div>
  );
}

// Procedural forklift — no GLB to preload.
