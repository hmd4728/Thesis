import { forwardRef, useImperativeHandle, useRef } from 'react';
import * as THREE from 'three';

/**
 * Procedural low-poly AGV forklift built from R3F primitives.
 *
 * Footprint shrunk to ~0.62w × 0.92d so two forklifts at adjacent cells don't
 * visually overlap inside a 1-unit grid.
 *
 * Exposes refs through an imperative handle so the SimulationExperience can
 * animate:
 *   - mastCarriage (local Y) → mast lifting on PICK / carry
 *   - forkPair      → carton attachment anchor (carton-on-fork)
 *   - body          → body bounce while moving
 *
 * NOTE: wheel spin intentionally NOT exposed (rolling a cylinder offset from a
 * parent group caused a "ferris wheel" effect; we drop the animation entirely).
 */
export type ForkliftHandle = {
  mastCarriage: THREE.Group | null;
  forkPair: THREE.Group | null;
  body: THREE.Group | null;
};

const COLOR_BODY = '#f1c83a';
const COLOR_BODY_DARK = '#c89e23';
const COLOR_CABIN_FRAME = '#1f1f1f';
const COLOR_CABIN_GLASS = '#a8d4ff';
const COLOR_MAST = '#262626';
const COLOR_FORK = '#bcbcbc';
const COLOR_TIRE = '#141414';
const COLOR_HUB = '#3a3a3a';
const COLOR_LIGHT = '#ffe98a';
const COLOR_BEACON = '#ff5b00';

function Tire({
  position,
  radius = 0.1,
  width = 0.075,
}: {
  position: [number, number, number];
  radius?: number;
  width?: number;
}) {
  return (
    <group position={position}>
      <mesh rotation={[0, 0, Math.PI / 2]} castShadow>
        <cylinderGeometry args={[radius, radius, width, 16]} />
        <meshStandardMaterial color={COLOR_TIRE} roughness={0.82} metalness={0.02} />
      </mesh>
      <mesh rotation={[0, 0, Math.PI / 2]}>
        <cylinderGeometry args={[radius * 0.55, radius * 0.55, width + 0.005, 10]} />
        <meshStandardMaterial color={COLOR_HUB} roughness={0.4} metalness={0.6} />
      </mesh>
    </group>
  );
}

export const ForkliftMesh = forwardRef<ForkliftHandle>(function ForkliftMesh(_props, ref) {
  const bodyRef = useRef<THREE.Group>(null);
  const mastCarriageRef = useRef<THREE.Group>(null);
  const forkPairRef = useRef<THREE.Group>(null);

  useImperativeHandle(ref, () => ({
    get mastCarriage() { return mastCarriageRef.current; },
    get forkPair() { return forkPairRef.current; },
    get body() { return bodyRef.current; },
  }), []);

  // Forklift faces +Z. Origin at vehicle center, ground = Y0.
  // Footprint: width 0.62, length 0.92 (body z ∈ [-0.46, +0.46]).

  return (
    <group>
      {/* ============================ BODY (bounces) ============================ */}
      <group ref={bodyRef}>
        {/* Chassis */}
        <mesh position={[0, 0.22, -0.05]} castShadow receiveShadow>
          <boxGeometry args={[0.56, 0.32, 0.52]} />
          <meshStandardMaterial color={COLOR_BODY} roughness={0.55} metalness={0.18} />
        </mesh>

        {/* Counterweight rear */}
        <mesh position={[0, 0.26, -0.35]} castShadow>
          <boxGeometry args={[0.6, 0.4, 0.22]} />
          <meshStandardMaterial color={COLOR_BODY_DARK} roughness={0.62} metalness={0.18} />
        </mesh>

        {/* Bottom dark skirt */}
        <mesh position={[0, 0.08, -0.05]} castShadow>
          <boxGeometry args={[0.62, 0.12, 0.56]} />
          <meshStandardMaterial color="#2a2a2a" roughness={0.78} metalness={0.05} />
        </mesh>

        {/* Hood */}
        <mesh position={[0, 0.5, -0.28]} castShadow>
          <boxGeometry args={[0.46, 0.12, 0.32]} />
          <meshStandardMaterial color={COLOR_BODY} roughness={0.5} metalness={0.2} />
        </mesh>

        {/* Operator seat back */}
        <mesh position={[0, 0.64, -0.25]} castShadow>
          <boxGeometry args={[0.32, 0.2, 0.07]} />
          <meshStandardMaterial color="#1f1f1f" roughness={0.6} />
        </mesh>
        {/* Operator seat */}
        <mesh position={[0, 0.56, -0.18]} castShadow>
          <boxGeometry args={[0.32, 0.06, 0.22]} />
          <meshStandardMaterial color="#1f1f1f" roughness={0.6} />
        </mesh>

        {/* Steering wheel column */}
        <mesh position={[0, 0.58, -0.02]} rotation={[Math.PI / 5, 0, 0]} castShadow>
          <cylinderGeometry args={[0.02, 0.02, 0.22, 8]} />
          <meshStandardMaterial color="#1a1a1a" roughness={0.4} metalness={0.5} />
        </mesh>
        {/* Steering wheel ring */}
        <mesh position={[0, 0.68, 0.05]} rotation={[Math.PI / 2.3, 0, 0]} castShadow>
          <torusGeometry args={[0.07, 0.013, 8, 16]} />
          <meshStandardMaterial color="#1a1a1a" roughness={0.4} />
        </mesh>

        {/* Cabin frame — 4 vertical pillars */}
        {[
          [-0.28, 0.86, 0.08],
          [0.28, 0.86, 0.08],
          [-0.28, 0.86, -0.4],
          [0.28, 0.86, -0.4],
        ].map((p, i) => (
          <mesh key={`pillar-${i}`} position={p as [number, number, number]} castShadow>
            <boxGeometry args={[0.035, 0.5, 0.035]} />
            <meshStandardMaterial color={COLOR_CABIN_FRAME} roughness={0.5} metalness={0.4} />
          </mesh>
        ))}
        {/* Cabin roof */}
        <mesh position={[0, 1.13, -0.16]} castShadow>
          <boxGeometry args={[0.62, 0.04, 0.55]} />
          <meshStandardMaterial color={COLOR_CABIN_FRAME} roughness={0.5} metalness={0.4} />
        </mesh>
        {/* Glass canopy hint */}
        <mesh position={[0, 1.11, -0.16]}>
          <boxGeometry args={[0.58, 0.005, 0.5]} />
          <meshStandardMaterial color={COLOR_CABIN_GLASS} transparent opacity={0.28} />
        </mesh>

        {/* Beacon */}
        <mesh position={[0, 1.19, -0.16]} castShadow>
          <cylinderGeometry args={[0.04, 0.04, 0.065, 10]} />
          <meshStandardMaterial color={COLOR_BEACON} emissive={COLOR_BEACON} emissiveIntensity={0.55} />
        </mesh>

        {/* Headlights */}
        {[-0.2, 0.2].map((x) => (
          <mesh key={`hl-${x}`} position={[x, 0.26, 0.24]}>
            <boxGeometry args={[0.09, 0.06, 0.03]} />
            <meshStandardMaterial color={COLOR_LIGHT} emissive={COLOR_LIGHT} emissiveIntensity={0.6} />
          </mesh>
        ))}

        {/* Rear license plate */}
        <mesh position={[0, 0.26, -0.47]}>
          <boxGeometry args={[0.24, 0.06, 0.004]} />
          <meshStandardMaterial color="#101010" roughness={0.4} />
        </mesh>
      </group>

      {/* ============================ MAST ============================ */}
      <group position={[0, 0, 0.3]}>
        {/* Outer mast rails */}
        {[-0.22, 0.22].map((x) => (
          <mesh key={`mast-outer-${x}`} position={[x, 1.6, 0]} castShadow>
            <boxGeometry args={[0.045, 3.2, 0.055]} />
            <meshStandardMaterial color={COLOR_MAST} roughness={0.5} metalness={0.55} />
          </mesh>
        ))}
        {/* Inner mast rails */}
        {[-0.16, 0.16].map((x) => (
          <mesh key={`mast-inner-${x}`} position={[x, 1.6, 0.04]}>
            <boxGeometry args={[0.03, 3.1, 0.035]} />
            <meshStandardMaterial color="#3a3a3a" roughness={0.45} metalness={0.6} />
          </mesh>
        ))}
        {/* Mast top crossbar */}
        <mesh position={[0, 3.15, 0]} castShadow>
          <boxGeometry args={[0.52, 0.045, 0.055]} />
          <meshStandardMaterial color={COLOR_MAST} roughness={0.5} metalness={0.55} />
        </mesh>

        {/* Mast carriage (animated Y) */}
        <group ref={mastCarriageRef} position={[0, 0.18, 0.06]}>
          {/* Back plate */}
          <mesh castShadow>
            <boxGeometry args={[0.46, 0.24, 0.03]} />
            <meshStandardMaterial color={COLOR_FORK} roughness={0.42} metalness={0.55} />
          </mesh>
          <mesh position={[0, -0.08, 0.015]}>
            <boxGeometry args={[0.5, 0.04, 0.025]} />
            <meshStandardMaterial color="#9a9a9a" roughness={0.45} metalness={0.6} />
          </mesh>

          {/* Forks */}
          <group ref={forkPairRef} position={[0, -0.1, 0.22]}>
            {[-0.13, 0.13].map((x) => (
              <mesh key={`fork-${x}`} position={[x, 0, 0]} castShadow>
                <boxGeometry args={[0.042, 0.032, 0.42]} />
                <meshStandardMaterial color={COLOR_FORK} roughness={0.32} metalness={0.65} />
              </mesh>
            ))}
            {[-0.13, 0.13].map((x) => (
              <mesh key={`forktip-${x}`} position={[x, -0.004, 0.22]} castShadow>
                <boxGeometry args={[0.042, 0.02, 0.03]} />
                <meshStandardMaterial color={COLOR_FORK} roughness={0.3} metalness={0.7} />
              </mesh>
            ))}
          </group>
        </group>

        {/* Hydraulic cylinders */}
        {[-0.3, 0.3].map((x) => (
          <mesh key={`hyd-${x}`} position={[x, 1.5, -0.03]} castShadow>
            <cylinderGeometry args={[0.02, 0.02, 2.6, 10]} />
            <meshStandardMaterial color="#bdbdbd" roughness={0.3} metalness={0.85} />
          </mesh>
        ))}
      </group>

      {/* ============================ WHEELS (static, no spin) ============================ */}
      <Tire position={[-0.28, 0.1, 0.18]} radius={0.1} width={0.085} />
      <Tire position={[0.28, 0.1, 0.18]} radius={0.1} width={0.085} />
      <Tire position={[-0.24, 0.09, -0.42]} radius={0.09} width={0.07} />
      <Tire position={[0.24, 0.09, -0.42]} radius={0.09} width={0.07} />
    </group>
  );
});
