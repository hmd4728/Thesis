import { useStore } from '../../store/useStore';
import { useMemo, useRef, useEffect } from 'react';
import * as THREE from 'three';

const CARTON_COLORS = [0xe8913a, 0xd4763a, 0xc9a84c, 0xb8865c, 0xd49a4c, 0xc4724a];
const SHELF_HEIGHT = 0.4;

export function Cartons3D() {
  const cartons = useStore(s => s.cartons);
  const highlighted = useStore(s => s.highlightedCarton);
  const highlightedSkuCartons = useStore(s => s.highlightedSkuCartons);
  const simulationPaths = useStore(s => s.simulationPaths);
  const currentStep = useStore(s => s.currentStep);
  const meshRef = useRef<THREE.InstancedMesh>(null);

  const pickedCartonCoords = useMemo(() => {
    if (simulationPaths.length === 0) return new Set<string>();

    const picked = new Set<string>();
    for (const vp of simulationPaths) {
      let lastPickCoord: string | null = null;
      for (let s = 0; s <= Math.min(currentStep, vp.path.length - 1); s++) {
        const step = vp.path[s];
        if (step.action === 'pick' && step.pickPos) {
          lastPickCoord = `${step.pickPos.x},${step.pickPos.y}`;
        } else if (step.action === 'drop') {
          lastPickCoord = null;
        }
      }
      if (lastPickCoord) picked.add(lastPickCoord);
    }
    return picked;
  }, [simulationPaths, currentStep]);

  const cartonData = useMemo(() => {
    return cartons.map(c => {
      const coordKey = `${c.coordinate.x},${c.coordinate.y}`;
      return {
        id: c.id,
        x: c.coordinate.x,
        z: c.coordinate.y,
        y: c.cellLevel * SHELF_HEIGHT - SHELF_HEIGHT * 0.5 + 0.05,
        colorIdx: Math.abs(c.sku.split('').reduce((a, b) => a + b.charCodeAt(0), 0)) % CARTON_COLORS.length,
        hidden: pickedCartonCoords.has(coordKey),
      };
    });
  }, [cartons, pickedCartonCoords]);

  useEffect(() => {
    if (!meshRef.current || cartonData.length === 0) return;

    const matrix = new THREE.Matrix4();
    const color = new THREE.Color();
    const zeroScale = new THREE.Matrix4().makeScale(0, 0, 0);

    for (let i = 0; i < cartonData.length; i++) {
      const c = cartonData[i];

      if (c.hidden) {
        meshRef.current.setMatrixAt(i, zeroScale);
      } else {
        matrix.makeTranslation(c.x, c.y, c.z);
        meshRef.current.setMatrixAt(i, matrix);
      }

      if (highlighted === c.id) {
        color.set(0xff4444);
      } else if (highlightedSkuCartons.has(c.id)) {
        color.set(0x4488ff);
      } else {
        color.set(CARTON_COLORS[c.colorIdx]);
      }
      meshRef.current.setColorAt(i, color);
    }

    meshRef.current.instanceMatrix.needsUpdate = true;
    if (meshRef.current.instanceColor) meshRef.current.instanceColor.needsUpdate = true;
  }, [cartonData, highlighted, highlightedSkuCartons]);

  if (cartonData.length === 0) return null;

  return (
    <instancedMesh ref={meshRef} args={[undefined, undefined, cartonData.length]} castShadow>
      <boxGeometry args={[0.3, 0.22, 0.3]} />
      <meshStandardMaterial roughness={0.7} />
    </instancedMesh>
  );
}
