import { create } from 'zustand';
import type {
  LayoutData, BlockData, Product, Carton, Order, VehicleData,
  ActivePanel, PreviewResult, VehicleWithJob, XyCoordinate,
  AuthSession, Wave, SchedulerPolicy, ToastMessage, Conflict,
} from '../types';
import { computeCartonCoordinate } from '../utils/coordinates';

interface WarehouseStore {
  // Data
  layout: LayoutData | null;
  blocks: BlockData[];
  products: Product[];
  cartons: Carton[];
  orders: Order[];
  vehicles: VehicleData[];
  waves: Wave[];
  schedulerPolicy: SchedulerPolicy | null;
  session: AuthSession | null;
  apiStatus: 'offline' | 'connected' | 'error';
  apiError: string | null;

  // UI
  activePanel: ActivePanel;
  setActivePanel: (panel: ActivePanel) => void;
  highlightedCarton: string | null;
  setHighlightedCarton: (id: string | null) => void;
  highlightedSkuCartons: Set<string>;
  setHighlightedSkuCartons: (ids: Set<string>) => void;
  followVehicle: string | null;
  setFollowVehicle: (code: string | null) => void;
  toasts: ToastMessage[];
  addToast: (toast: Omit<ToastMessage, 'id' | 'duration'> & { duration?: number }) => string;
  removeToast: (id: string) => void;

  // Bulk data setters
  setLayout: (layout: LayoutData) => void;
  setBlocks: (blocks: BlockData[]) => void;
  setProducts: (products: Product[]) => void;
  setCartons: (cartons: Carton[]) => void;
  setOrders: (orders: Order[]) => void;
  setVehicles: (vehicles: VehicleData[]) => void;
  setWaves: (waves: Wave[]) => void;
  setSchedulerPolicy: (policy: SchedulerPolicy | null) => void;
  setSession: (session: AuthSession | null) => void;
  setApiStatus: (status: 'offline' | 'connected' | 'error', error?: string | null) => void;

  // Product CRUD
  addProduct: (product: Product) => void;
  updateProduct: (id: string, updates: Partial<Product>) => void;
  removeProduct: (id: string) => void;

  // Carton CRUD
  addCarton: (carton: Omit<Carton, 'coordinate'>) => void;
  updateCarton: (id: string, updates: Partial<Omit<Carton, 'coordinate'>>) => void;
  removeCarton: (id: string) => void;

  // Vehicle CRUD
  addVehicle: (vehicle: VehicleData) => void;
  updateVehicle: (code: string, updates: Partial<VehicleData>) => void;
  removeVehicle: (code: string) => void;

  isDataLoaded: () => boolean;

  // Algorithm results
  previewResult: PreviewResult | null;
  setPreviewResult: (result: PreviewResult | null) => void;
  isComputingPreview: boolean;
  setIsComputingPreview: (v: boolean) => void;

  // Simulation
  selectedAlgorithm: 'ca' | 'cbs' | 'eecbs' | null;
  setSelectedAlgorithm: (algo: 'ca' | 'cbs' | 'eecbs' | null) => void;
  simulationPaths: VehicleWithJob[];
  setSimulationPaths: (paths: VehicleWithJob[]) => void;
  isPlaying: boolean;
  setIsPlaying: (v: boolean) => void;
  speed: number;
  setSpeed: (s: number) => void;
  currentStep: number;
  setCurrentStep: (s: number) => void;
  totalSteps: number;
  setTotalSteps: (s: number) => void;
  resetSimulation: () => void;

  // Live execution
  isLiveExecution: boolean;
  setIsLiveExecution: (v: boolean) => void;
  syncedPicks: Set<string>;
  addSyncedPick: (key: string) => void;
  syncedFinishes: Set<string>;
  addSyncedFinish: (vehicleCode: string) => void;
  resetLiveExecution: () => void;

  // Monitor
  showAllPaths: boolean;
  setShowAllPaths: (v: boolean) => void;
  selectedVehiclePath: string | null;
  setSelectedVehiclePath: (code: string | null) => void;

  // Camera
  cameraTarget: XyCoordinate | null;
  setCameraTarget: (pos: XyCoordinate | null) => void;
  cameraMode: 'orbit' | 'walk' | 'flight';
  setCameraMode: (mode: 'orbit' | 'walk' | 'flight') => void;
  graphicsQuality: 'low' | 'medium' | 'high';
  setGraphicsQuality: (q: 'low' | 'medium' | 'high') => void;

  // Sim interaction
  selectedConflict: (Conflict & { vehicleCode: string }) | null;
  setSelectedConflict: (c: (Conflict & { vehicleCode: string }) | null) => void;
  selectedVehicleDetail: string | null;
  setSelectedVehicleDetail: (code: string | null) => void;
  topDownMode: boolean;
  setTopDownMode: (v: boolean) => void;

  clearAll: () => void;
}

export const useStore = create<WarehouseStore>((set, get) => ({
  layout: null,
  blocks: [],
  products: [],
  cartons: [],
  orders: [],
  vehicles: [],
  waves: [],
  schedulerPolicy: null,
  session: null,
  apiStatus: 'offline',
  apiError: null,

  activePanel: 'warehouse',
  setActivePanel: (panel) => set({ activePanel: panel }),
  highlightedCarton: null,
  setHighlightedCarton: (id) => set({ highlightedCarton: id }),
  highlightedSkuCartons: new Set(),
  setHighlightedSkuCartons: (ids) => set({ highlightedSkuCartons: ids }),
  followVehicle: null,
  setFollowVehicle: (code) => set({ followVehicle: code }),
  toasts: [],
  addToast: (toast) => {
    const id = crypto.randomUUID();
    const duration = toast.duration ?? 4000;
    const msg = { ...toast, id, duration };
    set((s) => ({ toasts: [...s.toasts, msg] }));
    if (duration > 0) setTimeout(() => get().removeToast(id), duration);
    return id;
  },
  removeToast: (id) => set((s) => ({ toasts: s.toasts.filter((t) => t.id !== id) })),

  setLayout: (layout) => set({ layout }),
  setBlocks: (blocks) => set({ blocks }),
  setProducts: (products) => set({ products }),
  setCartons: (cartons) => set({ cartons }),
  setOrders: (orders) => set({ orders }),
  setVehicles: (vehicles) => set({ vehicles }),
  setWaves: (waves) => set({ waves }),
  setSchedulerPolicy: (policy) => set({ schedulerPolicy: policy }),
  setSession: (session) => set({ session }),
  setApiStatus: (status, error = null) => set({ apiStatus: status, apiError: error }),

  addProduct: (product) => set((s) => ({ products: [...s.products, product] })),
  updateProduct: (id, updates) => set((s) => ({ products: s.products.map((p) => (p.id === id ? { ...p, ...updates } : p)) })),
  removeProduct: (id) => set((s) => ({ products: s.products.filter((p) => p.id !== id) })),

  addCarton: (carton) => set((s) => {
    const coord = computeCartonCoordinate(carton, s.blocks);
    return { cartons: [...s.cartons, { ...carton, coordinate: coord }] };
  }),
  updateCarton: (id, updates) => set((s) => ({
    cartons: s.cartons.map((c) => {
      if (c.id !== id) return c;
      const merged = { ...c, ...updates };
      return { ...merged, coordinate: computeCartonCoordinate(merged, s.blocks) };
    }),
  })),
  removeCarton: (id) => set((s) => ({ cartons: s.cartons.filter((c) => c.id !== id) })),

  addVehicle: (vehicle) => set((s) => ({ vehicles: [...s.vehicles, vehicle] })),
  updateVehicle: (code, updates) => set((s) => ({ vehicles: s.vehicles.map((v) => (v.code === code ? { ...v, ...updates } : v)) })),
  removeVehicle: (code) => set((s) => ({ vehicles: s.vehicles.filter((v) => v.code !== code) })),

  isDataLoaded: () => { const s = get(); return s.products.length > 0 || s.cartons.length > 0 || s.orders.length > 0; },

  previewResult: null,
  setPreviewResult: (result) => set({ previewResult: result }),
  isComputingPreview: false,
  setIsComputingPreview: (v) => set({ isComputingPreview: v }),

  selectedAlgorithm: null,
  setSelectedAlgorithm: (algo) => set({ selectedAlgorithm: algo }),
  simulationPaths: [],
  setSimulationPaths: (paths) => set({ simulationPaths: paths }),
  isPlaying: false,
  setIsPlaying: (v) => set({ isPlaying: v }),
  speed: 1,
  setSpeed: (s) => set({ speed: s }),
  currentStep: 0,
  setCurrentStep: (s) => set({ currentStep: s }),
  totalSteps: 0,
  setTotalSteps: (s) => set({ totalSteps: s }),
  resetSimulation: () => set({
    isPlaying: false, currentStep: 0, simulationPaths: [],
    selectedAlgorithm: null, totalSteps: 0,
    isLiveExecution: false, syncedPicks: new Set(), syncedFinishes: new Set(),
  }),

  isLiveExecution: false,
  setIsLiveExecution: (v) => set({ isLiveExecution: v }),
  syncedPicks: new Set(),
  addSyncedPick: (key) => set((s) => { const next = new Set(s.syncedPicks); next.add(key); return { syncedPicks: next }; }),
  syncedFinishes: new Set(),
  addSyncedFinish: (code) => set((s) => { const next = new Set(s.syncedFinishes); next.add(code); return { syncedFinishes: next }; }),
  resetLiveExecution: () => set({ isLiveExecution: false, syncedPicks: new Set(), syncedFinishes: new Set() }),

  showAllPaths: false,
  setShowAllPaths: (v) => set({ showAllPaths: v }),
  selectedVehiclePath: null,
  setSelectedVehiclePath: (code) => set({ selectedVehiclePath: code }),

  cameraTarget: null,
  setCameraTarget: (pos) => set({ cameraTarget: pos }),
  cameraMode: 'orbit' as const,
  setCameraMode: (mode) => set({ cameraMode: mode }),
  graphicsQuality: 'medium' as const,
  setGraphicsQuality: (q) => set({ graphicsQuality: q }),

  selectedConflict: null,
  setSelectedConflict: (c) => set({ selectedConflict: c }),
  selectedVehicleDetail: null,
  setSelectedVehicleDetail: (code) => set({ selectedVehicleDetail: code }),
  topDownMode: false,
  setTopDownMode: (v) => set({ topDownMode: v }),

  clearAll: () => set({
    layout: null, blocks: [], products: [], cartons: [],
    orders: [], vehicles: [], waves: [], schedulerPolicy: null, previewResult: null,
    simulationPaths: [], isPlaying: false, currentStep: 0,
    totalSteps: 0, selectedAlgorithm: null, activePanel: 'warehouse',
    highlightedSkuCartons: new Set(),
  }),
}));
