import { useStore } from '../../store/useStore';

export function Floor() {
  const layout = useStore(s => s.layout);
  if (!layout) return null;

  const rows = layout.matrix.length;
  const cols = layout.matrix[0]?.length || 0;
  const cx = cols / 2 - 0.5;
  const cz = rows / 2 - 0.5;

  return (
    <group>
      {/* Main floor plane */}
      <mesh receiveShadow position={[cx, -0.02, cz]} rotation={[-Math.PI / 2, 0, 0]}>
        <planeGeometry args={[cols + 4, rows + 4]} />
        <meshStandardMaterial color="#d0d4d8" roughness={0.85} metalness={0.05} />
      </mesh>
      {/* Subtle floor line grid for warehouse look */}
      <gridHelper
        args={[Math.max(rows, cols) + 4, Math.max(rows, cols) + 4, '#bbb', '#ccc']}
        position={[cx, -0.015, cz]}
      />
    </group>
  );
}
