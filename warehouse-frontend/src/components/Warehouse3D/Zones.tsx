import { useStore } from '../../store/useStore';
import { useMemo } from 'react';
import { Html } from '@react-three/drei';

export function Zones() {
  const layout = useStore(s => s.layout);

  const { startZones, dropZones } = useMemo(() => {
    const start: { x: number; z: number }[] = [];
    const drop: { x: number; z: number }[] = [];
    const matrix = layout?.matrix || [];
    for (let y = 0; y < matrix.length; y++) {
      for (let x = 0; x < (matrix[0]?.length || 0); x++) {
        const cell = matrix[y]?.[x];
        if (cell === 'x') start.push({ x, z: y });
        if (cell === 'y') drop.push({ x, z: y });
      }
    }
    return { startZones: start, dropZones: drop };
  }, [layout]);

  if (!layout) return null;

  return (
    <group>
      {startZones.map((pos, i) => (
        <mesh key={`start-${i}`} position={[pos.x, 0.02, pos.z]} receiveShadow>
          <boxGeometry args={[0.96, 0.04, 0.96]} />
          <meshStandardMaterial color="#4ade80" opacity={0.6} transparent />
        </mesh>
      ))}
      {dropZones.map((pos, i) => (
        <mesh key={`drop-${i}`} position={[pos.x, 0.02, pos.z]} receiveShadow>
          <boxGeometry args={[0.96, 0.04, 0.96]} />
          <meshStandardMaterial color="#60a5fa" opacity={0.6} transparent />
        </mesh>
      ))}
      {startZones.length > 0 && (
        <Html position={[startZones[0].x + 2, 1.5, startZones[0].z]} center>
          <div className="bg-green-500 text-white px-2 py-1 rounded text-xs font-bold whitespace-nowrap shadow">
            DEPOT (Start)
          </div>
        </Html>
      )}
      {dropZones.length > 0 && (
        <Html position={[dropZones[0].x + 4, 1.5, dropZones[0].z]} center>
          <div className="bg-blue-500 text-white px-2 py-1 rounded text-xs font-bold whitespace-nowrap shadow">
            DROP-OFF Zone
          </div>
        </Html>
      )}
    </group>
  );
}
