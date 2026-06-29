import { useStore } from '../../store/useStore';
import { useRef, useMemo } from 'react';
import { useFrame } from '@react-three/fiber';
import { Html } from '@react-three/drei';
import * as THREE from 'three';

const VEHICLE_COLORS = ['#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#10b981', '#f97316'];

export function Forklifts() {
  const vehicles = useStore(s => s.vehicles);
  const simulationPaths = useStore(s => s.simulationPaths);
  const currentStep = useStore(s => s.currentStep);
  const followVehicle = useStore(s => s.followVehicle);

  const vehiclePositions = useMemo(() => {
    return vehicles.map((v, i) => {
      const simV = simulationPaths.find(sv => sv.code === v.code);
      let pos = { x: v.startPos.x, y: v.startPos.y };
      let action: string = 'idle';
      let carrying = false;

      if (simV && simV.path.length > 0) {
        const stepIdx = Math.min(currentStep, simV.path.length - 1);
        const step = simV.path[stepIdx];
        if (step) {
          pos = { x: step.x, y: step.y };
          action = step.action;
        }

        for (let s = stepIdx; s >= 0; s--) {
          const a = simV.path[s].action;
          if (a === 'pick') { carrying = true; break; }
          if (a === 'drop') { carrying = false; break; }
        }
      }

      return { ...v, worldX: pos.x, worldZ: pos.y, action, colorIdx: i, carrying };
    });
  }, [vehicles, simulationPaths, currentStep]);

  return (
    <group>
      {vehiclePositions.map((v) => (
        <ForkliftModel
          key={v.code}
          x={v.worldX}
          z={v.worldZ}
          color={VEHICLE_COLORS[v.colorIdx % VEHICLE_COLORS.length]}
          code={v.code}
          action={v.action}
          isFollowed={followVehicle === v.code}
          carrying={v.carrying}
        />
      ))}
    </group>
  );
}

function ForkliftModel({ x, z, color, code, action, isFollowed, carrying }: {
  x: number; z: number; color: string; code: string; action: string; isFollowed: boolean; carrying: boolean;
}) {
  const groupRef = useRef<THREE.Group>(null);
  const targetPos = useMemo(() => new THREE.Vector3(x, 0, z), [x, z]);

  useFrame(() => {
    if (groupRef.current) {
      groupRef.current.position.lerp(targetPos, 0.15);
    }
  });

  const statusColor = action === 'pick' ? '#3b82f6' : action === 'drop' ? '#10b981' : action === 'stop' ? '#ef4444' : '#f59e0b';

  return (
    <group ref={groupRef} position={[x, 0, z]}>
      {/* Body */}
      <mesh position={[0, 0.25, 0]} castShadow>
        <boxGeometry args={[0.5, 0.3, 0.7]} />
        <meshStandardMaterial color={color} roughness={0.5} />
      </mesh>
      {/* Cabin */}
      <mesh position={[0, 0.5, -0.1]} castShadow>
        <boxGeometry args={[0.4, 0.2, 0.4]} />
        <meshStandardMaterial color={color} roughness={0.4} metalness={0.2} />
      </mesh>
      {/* Mast */}
      <mesh position={[0, 0.5, 0.3]} castShadow>
        <boxGeometry args={[0.06, 0.7, 0.06]} />
        <meshStandardMaterial color="#444" metalness={0.8} roughness={0.2} />
      </mesh>
      {/* Fork tines */}
      <mesh position={[-0.12, 0.1, 0.5]} castShadow>
        <boxGeometry args={[0.06, 0.03, 0.35]} />
        <meshStandardMaterial color="#666" metalness={0.7} roughness={0.3} />
      </mesh>
      <mesh position={[0.12, 0.1, 0.5]} castShadow>
        <boxGeometry args={[0.06, 0.03, 0.35]} />
        <meshStandardMaterial color="#666" metalness={0.7} roughness={0.3} />
      </mesh>
      {/* Carried carton on forks */}
      {carrying && (
        <mesh position={[0, 0.25, 0.5]} castShadow>
          <boxGeometry args={[0.25, 0.2, 0.25]} />
          <meshStandardMaterial color="#e8913a" roughness={0.7} />
        </mesh>
      )}
      {/* Wheels */}
      {[[-0.25, 0.06, -0.25], [0.25, 0.06, -0.25], [-0.2, 0.06, 0.25], [0.2, 0.06, 0.25]].map(([wx, wy, wz], i) => (
        <mesh key={i} position={[wx, wy, wz]} rotation={[0, 0, Math.PI / 2]}>
          <cylinderGeometry args={[0.06, 0.06, 0.08, 8]} />
          <meshStandardMaterial color="#333" />
        </mesh>
      ))}
      {/* Label */}
      <Html position={[0, 1.1, 0]} center>
        <div className={`px-1.5 py-0.5 rounded text-[10px] font-bold whitespace-nowrap shadow ${isFollowed ? 'ring-2 ring-yellow-400' : ''}`}
             style={{ backgroundColor: statusColor, color: 'white' }}>
          {code}
        </div>
      </Html>
    </group>
  );
}
