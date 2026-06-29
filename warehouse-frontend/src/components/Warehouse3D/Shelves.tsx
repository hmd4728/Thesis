import { useStore } from '../../store/useStore';
import { useMemo, useRef, useEffect } from 'react';
import * as THREE from 'three';

const SHELF_HEIGHT = 0.4;
const SHELF_LEVELS = 4;

export function Shelves() {
  const layout = useStore(s => s.layout);
  const shelfRef = useRef<THREE.InstancedMesh>(null);
  const postRef = useRef<THREE.InstancedMesh>(null);

  const shelfPositions = useMemo(() => {
    if (!layout) return [];
    const positions: { x: number; z: number }[] = [];
    for (let y = 0; y < layout.matrix.length; y++) {
      for (let x = 0; x < (layout.matrix[0]?.length || 0); x++) {
        if (layout.matrix[y]?.[x] === '6') {
          positions.push({ x, z: y });
        }
      }
    }
    return positions;
  }, [layout]);

  const shelfCount = shelfPositions.length * SHELF_LEVELS;
  const postCount = shelfPositions.length * 4;

  useEffect(() => {
    if (!shelfRef.current || !postRef.current || shelfPositions.length === 0) return;

    const shelfMatrix = new THREE.Matrix4();
    const postMatrix = new THREE.Matrix4();
    const totalHeight = SHELF_LEVELS * SHELF_HEIGHT;
    let shelfIdx = 0;
    let postIdx = 0;

    for (const pos of shelfPositions) {
      for (let level = 0; level < SHELF_LEVELS; level++) {
        shelfMatrix.makeTranslation(pos.x, (level + 1) * SHELF_HEIGHT - 0.01, pos.z);
        shelfRef.current.setMatrixAt(shelfIdx++, shelfMatrix);
      }

      const offsets = [[-0.4, -0.4], [-0.4, 0.4], [0.4, -0.4], [0.4, 0.4]];
      for (const [px, pz] of offsets) {
        postMatrix.makeTranslation(pos.x + px, totalHeight / 2, pos.z + pz);
        postRef.current.setMatrixAt(postIdx++, postMatrix);
      }
    }

    shelfRef.current.instanceMatrix.needsUpdate = true;
    postRef.current.instanceMatrix.needsUpdate = true;
  }, [shelfPositions]);

  if (shelfPositions.length === 0) return null;

  return (
    <group>
      <instancedMesh ref={shelfRef} args={[undefined, undefined, shelfCount]} castShadow receiveShadow>
        <boxGeometry args={[0.88, 0.02, 0.88]} />
        <meshStandardMaterial color="#7a8a9a" metalness={0.4} roughness={0.5} />
      </instancedMesh>
      <instancedMesh ref={postRef} args={[undefined, undefined, postCount]} castShadow>
        <boxGeometry args={[0.04, SHELF_LEVELS * SHELF_HEIGHT, 0.04]} />
        <meshStandardMaterial color="#5a6a7a" metalness={0.6} roughness={0.3} />
      </instancedMesh>
    </group>
  );
}
