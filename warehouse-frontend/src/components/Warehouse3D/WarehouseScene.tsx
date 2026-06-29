import { Suspense } from 'react';
import { Canvas } from '@react-three/fiber';
import { OrbitControls } from '@react-three/drei';
import { useStore } from '../../store/useStore';
import { Floor } from './Floor';
import { Shelves } from './Shelves';
import { Forklifts } from './Forklifts';
import { PathLines } from './PathLines';
import { Zones } from './Zones';
import { Cartons3D } from './Cartons3D';

export function WarehouseScene() {
  const layout = useStore(s => s.layout);

  if (!layout) {
    return (
      <div className="absolute inset-0 flex items-center justify-center bg-gradient-to-br from-slate-100 to-slate-200">
        <div className="text-center">
          <div className="text-6xl mb-4 text-slate-300">
            <svg className="w-24 h-24 mx-auto" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1} d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4" />
            </svg>
          </div>
          <p className="text-slate-500 text-lg font-medium">No warehouse loaded</p>
          <p className="text-slate-400 text-sm mt-1">Upload layout files or load demo data from Setup</p>
        </div>
      </div>
    );
  }

  const rows = layout.matrix.length;
  const cols = layout.matrix[0]?.length || 0;

  return (
    <div className="absolute inset-0">
      <Canvas shadows gl={{ antialias: true, alpha: false }} style={{ background: '#e8ecf1' }}>
        <OrbitControls
          target={[cols / 2, 0, rows / 2]}
          maxPolarAngle={Math.PI / 2.1}
          minDistance={5}
          maxDistance={Math.max(rows, cols) * 2}
        />
        <ambientLight intensity={0.65} />
        <directionalLight
          position={[cols * 0.3, 40, -rows * 0.2]}
          intensity={0.8}
          castShadow
          shadow-mapSize-width={2048}
          shadow-mapSize-height={2048}
          shadow-camera-left={-cols}
          shadow-camera-right={cols}
          shadow-camera-top={rows}
          shadow-camera-bottom={-rows}
        />
        <hemisphereLight args={['#b1d8ff', '#f0f0f0', 0.3]} />
        <Suspense fallback={null}>
          <Floor />
          <Shelves />
          <Cartons3D />
          <Zones />
          <Forklifts />
          <PathLines />
        </Suspense>

        <gridHelper args={[Math.max(rows, cols) * 2, Math.max(rows, cols) * 2, '#ccc', '#e0e0e0']} position={[cols * 0.5, -0.01, rows * 0.5]} />
      </Canvas>
    </div>
  );
}
