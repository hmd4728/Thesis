import { useStore } from '../../store/useStore';
import { useMemo } from 'react';
import * as THREE from 'three';
import { Line } from '@react-three/drei';

const PATH_COLORS = ['#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#10b981', '#f97316'];

export function PathLines() {
  const simulationPaths = useStore(s => s.simulationPaths);
  const showAllPaths = useStore(s => s.showAllPaths);
  const selectedVehiclePath = useStore(s => s.selectedVehiclePath);
  const currentStep = useStore(s => s.currentStep);

  const lines = useMemo(() => {
    if (!showAllPaths && !selectedVehiclePath) return [];

    return simulationPaths
      .filter(v => showAllPaths || v.code === selectedVehiclePath)
      .map((v, i) => {
        const points = v.path
          .slice(0, currentStep + 1)
          .filter(s => s.action === 'move' || s.action === 'stop')
          .map(s => new THREE.Vector3(s.x, 0.15, s.y));

        const color = PATH_COLORS[i % PATH_COLORS.length];
        const conflicts = v.conflicts?.flat() || [];
        const conflictPoints = conflicts.map(c =>
          new THREE.Vector3(c.coordinate.x, 0.5, c.coordinate.y)
        );

        return { code: v.code, points, color, conflictPoints };
      });
  }, [simulationPaths, showAllPaths, selectedVehiclePath, currentStep]);

  return (
    <group>
      {lines.map(line => (
        <group key={line.code}>
          {line.points.length >= 2 && (
            <Line
              points={line.points}
              color={line.color}
              lineWidth={2}
            />
          )}
          {line.conflictPoints.map((cp, i) => (
            <mesh key={`conflict-${i}`} position={cp}>
              <sphereGeometry args={[0.15, 8, 8]} />
              <meshStandardMaterial color="#ff0000" emissive="#ff0000" emissiveIntensity={0.5} />
            </mesh>
          ))}
        </group>
      ))}
    </group>
  );
}
