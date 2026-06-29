export interface XyCoordinate {
  x: number;
  y: number;
}

export interface XyzCoordinate {
  x: number;
  y: number;
  z: number;
}

export interface LayoutData {
  id?: string;
  name?: string;
  active?: boolean;
  matrix: string[][];
  vehicleStartPos: XyCoordinate;
  vehicleDropPos: XyCoordinate;
  vehicleAreaWidth: number;
  vehicleAreaHeight: number;
  vehicleCellMovingTime?: number;
  vehiclePickingTime?: number;
}

export interface LayoutSummary {
  id: string;
  name: string;
  vehicleAreaWidth: number;
  vehicleAreaHeight: number;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  updatedBy?: string;
}

export interface LayoutRecord {
  layout: LayoutData;
  blocks: BlockData[];
}

export interface BlockData {
  rootXCoordinate: number;
  rootYCoordinate: number;
  direction: 'vertical' | 'horizontal';
  numberOfShelf: number;
  blockOrder: number;
}

export interface Product {
  id: string;
  name: string;
  sku: string;
  quantity: number;
  description?: string;
  unit?: string;
  layoutId?: string;
}

export interface Carton {
  id: string;
  sku: string;
  quantity: number;
  blockOrder: number;
  shelfOrder: number;
  cellOrder: number;
  cellLevel: number;
  coordinate: XyzCoordinate;
  layoutId?: string;
}

export interface AlgoCarton {
  id: string;
  shelfOrder: number;
  coordinate: XyzCoordinate;
}

export interface Job {
  cartons: AlgoCarton[];
}

export interface Orderline {
  sku: string;
  quantity: number;
}

export interface Order {
  id: string;
  code?: string;
  layoutId?: string;
  arrivalTime: string;
  status: 'pending' | 'processing' | 'fulfilled' | 'cancelled';
  waveId: string | null;
  orderlines: Orderline[];
}

export type StepAction = 'move' | 'stop' | 'pick' | 'drop';

export interface Step {
  x: number;
  y: number;
  action: StepAction;
  pickPos?: XyCoordinate & { z?: number };
}

export interface Conflict {
  coordinate: XyCoordinate;
  resolution: 'detour' | 'wait';
  t: number;
  conflictType: 'vertex' | 'edge';
  vehicleCode: string;
}

export type VehicleStatus = 'idle' | 'picking' | 'dropping_off' | 'done';

export type VehicleSimStatus =
  | 'idle'
  | 'moving_to_pick'
  | 'picking_up'
  | 'dropping_off'
  | 'dropping'
  | 'returning';

export const VEHICLE_SIM_STATUS_COLOR: Record<VehicleSimStatus, string> = {
  idle: '#6b7280',
  moving_to_pick: '#3b82f6',
  picking_up: '#eab308',
  dropping_off: '#10b981',
  dropping: '#a855f7',
  returning: '#06b6d4',
};

export interface VehicleData {
  id?: string;
  code: string;
  startPos: XyCoordinate;
  status: VehicleStatus | 'available' | 'maintenance' | 'offline';
  layoutId?: string;
  job?: BackendJob;
}

export interface VehicleWithJob {
  code: string;
  start: XyCoordinate;
  drop: XyCoordinate;
  job: Job;
  path: Step[];
  conflicts: Conflict[][];
}

export interface AlgoMetrics {
  estimatedPickingTime: number;
  totalPathLength: number;
  averagePathLength: number;
  estimatedVehiclesStoppingTime?: number;
  idleSteps?: number;
  conflictsResolved?: number;
  totalConstraintsAdded?: number;
}

export interface NoConflictResult {
  estimatedPickingTime: number;
  totalPathLength: number;
  averagePathLength: number;
  conflictsToResolve: { codes: string[]; t: number; x: number; y: number }[];
}

export interface AlgoResult {
  metrics: AlgoMetrics;
  vehicles: VehicleWithJob[];
}

export interface PreviewResult {
  noConflictResult: NoConflictResult;
  cooperativeAStarResult: AlgoResult;
  cbsResult: AlgoResult;
  eecbsResult?: AlgoResult;
  raw?: BackendJobsPreview;
}

export type ActivePanel = 'warehouse' | 'inventory' | 'orders' | 'vehicles' | 'plans' | 'monitor' | 'dashboard' | null;

export type ToastType = 'success' | 'error' | 'info';

export interface ToastMessage {
  id: string;
  type: ToastType;
  message: string;
  duration: number;
}

export interface SimulationState {
  isPlaying: boolean;
  speed: number;
  currentStep: number;
  totalSteps: number;
  selectedAlgorithm: 'ca' | 'cbs' | 'eecbs' | null;
  vehiclePaths: VehicleWithJob[];
}

export interface AuthUser {
  id: string;
  username: string;
  fullName: string;
  status: string;
  roles: string[];
}

export interface AuthSession {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  user: AuthUser;
}

export interface Wave {
  id: string;
  code: string;
  layoutId?: string;
  status: 'DRAFT' | 'READY' | 'EXECUTING' | 'FULFILLED' | 'CANCELLED' | string;
  source?: string;
  numberOfOrders: number;
  selectedVehicleIds: string[];
  selectedVehicleCodes: string[];
  estimatedPickingTime: number;
  avgOrderCompletionTime: number;
  estimatedVehiclesStoppingTime: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface SchedulerPolicy {
  id?: string;
  enabled: boolean;
  maxOrdersPerWave: number;
  maxVehiclesPerWave: number;
  autoPreview: boolean;
}

export interface BackendJob {
  id: string;
  waveId: string;
  vehicleCode: string;
  status: string;
  algo: string;
  cartons: { id: string; isPicked: boolean }[];
  steps: { coordinate: XyCoordinate; action: StepAction; pickPos?: XyCoordinate | null }[];
  isActive: boolean;
  conflicts: Conflict[][];
}

export interface BackendAlgoDetail {
  algoName: string;
  estimatedPickingTime: number;
  estimatedVehiclesStoppingTime: number;
  idleSteps: number;
  totalPathLength: number;
  averagePathLength: number;
  jobs: {
    vehicleCode: string;
    cartons: AlgoCarton[];
    steps: { coordinate: XyCoordinate; action: StepAction; pickPos?: XyCoordinate | null }[];
    conflicts: Conflict[][];
  }[];
  conflictsResolved?: number;
  totalConstraintsAdded?: number;
}

export interface BackendJobsPreview {
  id: string;
  active: boolean;
  withoutCollisionHandlingData: {
    estimatedPickingTime: number;
    totalPathLength: number;
    averagePathLength: number;
    conflictsToResolve?: { codes: string[]; t: number; x: number; y: number }[];
  };
  algoDetails: BackendAlgoDetail[];
}
