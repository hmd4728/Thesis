import type {
  AuthSession, BackendJobsPreview, BlockData, Carton, Conflict,
  LayoutData, LayoutRecord, LayoutSummary, Order, Product, SchedulerPolicy, Step, VehicleData, VehicleWithJob, Wave,
} from '../types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '/api';
const SESSION_KEY = 'warehouse.auth.session';
const SESSION_EXPIRED_EVENT = 'warehouse.auth.session-expired';

interface PaginatedResponse<T> {
  data: T[];
  total: number;
}

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

function parseJwtExpiration(token: string): number | null {
  try {
    const payload = JSON.parse(atob(token.split('.')[1] || '')) as { exp?: number };
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
  } catch {
    return null;
  }
}

function parseResponseBody(text: string): unknown {
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

function errorMessage(status: number, payload: unknown, fallback: string): string {
  if (payload && typeof payload === 'object') {
    const body = payload as Record<string, unknown>;
    const error = body.error || body.message;
    if (typeof error === 'string' && error.trim()) {
      return error;
    }
  }

  if (typeof payload === 'string' && payload.trim()) {
    const firstLine = payload.trim().split(/\r?\n/, 1)[0];
    return firstLine.length > 180 ? `${firstLine.slice(0, 177)}...` : firstLine;
  }

  return fallback || `Request failed with status ${status}`;
}

function saveSession(session: AuthSession) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

function clearSession() {
  localStorage.removeItem(SESSION_KEY);
}

function expireSession() {
  clearSession();
  window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
}

function storedSession(): AuthSession | null {
  const raw = localStorage.getItem(SESSION_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthSession;
  } catch {
    localStorage.removeItem(SESSION_KEY);
    return null;
  }
}

async function refreshStoredSession(session: AuthSession): Promise<AuthSession | null> {
  const response = await fetch(`${API_BASE}/auth/refresh`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: session.refreshToken }),
  });
  const text = await response.text();
  const payload = parseResponseBody(text);

  if (!response.ok || typeof payload === 'string' || payload === null) {
    expireSession();
    return null;
  }

  const nextSession = payload as AuthSession;
  saveSession(nextSession);
  return nextSession;
}

async function currentSession(): Promise<AuthSession | null> {
  const session = storedSession();
  if (!session) return null;

  const expiresAt = parseJwtExpiration(session.accessToken);
  if (expiresAt && expiresAt - Date.now() <= 30_000) {
    return refreshStoredSession(session);
  }

  return session;
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  const hadSession = storedSession() !== null;
  const session = await currentSession();
  const isAuthRequest = path.startsWith('/auth/');

  if (hadSession && !session && !isAuthRequest) {
    throw new ApiError(401, 'Session expired. Please log in again.');
  }

  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  if (session?.accessToken) {
    headers.set('Authorization', `Bearer ${session.accessToken}`);
  }

  const response = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const payload = parseResponseBody(text);
  if (!response.ok) {
    if (response.status === 401) {
      expireSession();
    }
    const message = errorMessage(response.status, payload, response.statusText || 'Request failed');
    throw new ApiError(response.status, message);
  }
  if (typeof payload === 'string') {
    throw new ApiError(response.status, errorMessage(response.status, payload, 'Expected JSON response from API'));
  }
  return payload as T;
}

function withLayoutQuery(path: string, layoutId?: string): string {
  if (!layoutId) return path;
  const separator = path.includes('?') ? '&' : '?';
  return `${path}${separator}layoutId=${encodeURIComponent(layoutId)}`;
}

function json<T>(path: string, method: string, body?: unknown): Promise<T> {
  return request<T>(path, { method, body: body ? JSON.stringify(body) : undefined });
}

function normalizeStatus(value?: string): VehicleData['status'] {
  const status = (value || 'AVAILABLE').toLowerCase();
  if (status === 'available') return 'available';
  if (status === 'picking') return 'picking';
  if (status === 'maintenance') return 'maintenance';
  if (status === 'offline') return 'offline';
  return 'idle';
}

function mapBlock(block: Record<string, unknown>): BlockData {
  return {
    rootXCoordinate: Number(block.rootXCoordinate),
    rootYCoordinate: Number(block.rootYCoordinate),
    direction: String(block.direction || 'VERTICAL').toLowerCase() as BlockData['direction'],
    numberOfShelf: Number(block.numberOfShelf),
    blockOrder: Number(block.blockOrder),
  };
}

export function mapLayout(raw: Record<string, unknown>): LayoutData {
  return {
    id: String(raw.id),
    name: String(raw.name || ''),
    active: Boolean(raw.active),
    matrix: raw.matrix as string[][],
    vehicleStartPos: (raw.vehicleStartPos || raw.startPos) as LayoutData['vehicleStartPos'],
    vehicleDropPos: (raw.vehicleDropPos || raw.dropPos) as LayoutData['vehicleDropPos'],
    vehicleAreaWidth: Number(raw.vehicleAreaWidth || 0),
    vehicleAreaHeight: Number(raw.vehicleAreaHeight || 0),
    vehicleCellMovingTime: Number(raw.vehicleCellMovingTime || 0),
    vehiclePickingTime: Number(raw.vehiclePickingTime || 0),
  };
}

export function mapLayoutSummary(raw: Record<string, unknown>): LayoutSummary {
  return {
    id: String(raw.id),
    name: String(raw.name || ''),
    vehicleAreaWidth: Number(raw.vehicleAreaWidth || 0),
    vehicleAreaHeight: Number(raw.vehicleAreaHeight || 0),
    createdAt: raw.createdAt ? String(raw.createdAt) : undefined,
    updatedAt: raw.updatedAt ? String(raw.updatedAt) : undefined,
    createdBy: raw.createdBy ? String(raw.createdBy) : undefined,
    updatedBy: raw.updatedBy ? String(raw.updatedBy) : undefined,
  };
}

export function mapLayoutRecord(raw: Record<string, unknown>): LayoutRecord {
  return {
    layout: mapLayout(raw),
    blocks: ((raw.blocks as Record<string, unknown>[] | undefined) || []).map(mapBlock),
  };
}

export function mapProduct(raw: Record<string, unknown>): Product {
  return {
    id: String(raw.id),
    sku: String(raw.sku || ''),
    name: String(raw.name || ''),
    quantity: Number(raw.quantity || 0),
    description: raw.description ? String(raw.description) : undefined,
    unit: raw.unit ? String(raw.unit) : undefined,
  };
}

export function mapCarton(raw: Record<string, unknown>): Carton {
  return {
    id: String(raw.id),
    sku: String(raw.sku || ''),
    quantity: Number(raw.quantity || 0),
    blockOrder: Number(raw.blockOrder || 0),
    shelfOrder: Number(raw.shelfOrder || 0),
    cellOrder: Number(raw.cellOrder || 0),
    cellLevel: Number(raw.cellLevel || 0),
    coordinate: raw.coordinate as Carton['coordinate'],
    layoutId: raw.layoutId ? String(raw.layoutId) : undefined,
  };
}

export function mapOrder(raw: Record<string, unknown>): Order {
  return {
    id: String(raw.id),
    code: raw.code ? String(raw.code) : undefined,
    layoutId: raw.layoutId ? String(raw.layoutId) : undefined,
    arrivalTime: String(raw.arrivalTime || new Date().toISOString()),
    status: String(raw.status || 'PENDING').toLowerCase() as Order['status'],
    waveId: raw.waveId ? String(raw.waveId) : null,
    orderlines: (raw.orderlines as Order['orderlines']) || [],
  };
}

export function mapVehicle(raw: Record<string, unknown>): VehicleData {
  return {
    id: String(raw.id),
    code: String(raw.code || ''),
    startPos: raw.startPos as VehicleData['startPos'],
    status: normalizeStatus(String(raw.status || 'AVAILABLE')),
    layoutId: raw.layoutId ? String(raw.layoutId) : undefined,
    job: raw.job ? raw.job as VehicleData['job'] : undefined,
  };
}

export function mapWave(raw: Record<string, unknown>): Wave {
  return {
    id: String(raw.id),
    code: String(raw.code || raw.id || ''),
    layoutId: raw.layoutId ? String(raw.layoutId) : undefined,
    status: String(raw.status || 'DRAFT'),
    source: raw.source ? String(raw.source) : undefined,
    numberOfOrders: Number(raw.numberOfOrders || 0),
    selectedVehicleIds: (raw.selectedVehicleIds as string[]) || [],
    selectedVehicleCodes: (raw.selectedVehicleCodes as string[]) || [],
    estimatedPickingTime: Number(raw.estimatedPickingTime || 0),
    avgOrderCompletionTime: Number(raw.avgOrderCompletionTime || 0),
    estimatedVehiclesStoppingTime: Number(raw.estimatedVehiclesStoppingTime || 0),
    createdAt: raw.createdAt ? String(raw.createdAt) : undefined,
    updatedAt: raw.updatedAt ? String(raw.updatedAt) : undefined,
  };
}

export function mapPreview(raw: BackendJobsPreview): import('../types').PreviewResult {
  const toVehicle = (job: BackendJobsPreview['algoDetails'][number]['jobs'][number]): VehicleWithJob => ({
    code: job.vehicleCode,
    start: job.steps[0]?.coordinate || { x: 0, y: 0 },
    drop: job.steps.find(s => s.action === 'drop')?.coordinate || job.steps.at(-1)?.coordinate || { x: 0, y: 0 },
    job: { cartons: job.cartons || [] },
    path: (job.steps || []).map((step): Step => ({
      x: step.coordinate.x,
      y: step.coordinate.y,
      action: step.action,
      pickPos: step.pickPos || undefined,
    })),
    conflicts: (job.conflicts || []) as Conflict[][],
  });

  const toAlgo = (name: string) => {
    const detail = raw.algoDetails?.find(a => a.algoName?.toLowerCase() === name);
    if (!detail) return undefined;
    return {
      metrics: {
        estimatedPickingTime: detail.estimatedPickingTime,
        totalPathLength: detail.totalPathLength,
        averagePathLength: detail.averagePathLength,
        estimatedVehiclesStoppingTime: detail.estimatedVehiclesStoppingTime,
        idleSteps: detail.idleSteps,
        conflictsResolved: detail.conflictsResolved,
        totalConstraintsAdded: detail.totalConstraintsAdded,
      },
      vehicles: (detail.jobs || []).map(toVehicle),
    };
  };

  const ca = toAlgo('ca') || toAlgo('cooperativeastar') || { metrics: { estimatedPickingTime: 0, totalPathLength: 0, averagePathLength: 0 }, vehicles: [] };
  const cbs = toAlgo('cbs') || { metrics: { estimatedPickingTime: 0, totalPathLength: 0, averagePathLength: 0 }, vehicles: [] };
  return {
    noConflictResult: {
      estimatedPickingTime: raw.withoutCollisionHandlingData?.estimatedPickingTime || 0,
      totalPathLength: raw.withoutCollisionHandlingData?.totalPathLength || 0,
      averagePathLength: raw.withoutCollisionHandlingData?.averagePathLength || 0,
      conflictsToResolve: raw.withoutCollisionHandlingData?.conflictsToResolve || [],
    },
    cooperativeAStarResult: ca,
    cbsResult: cbs,
    eecbsResult: toAlgo('eecbs'),
    raw,
  };
}

export function mapActiveJobsToSimulation(vehicles: VehicleData[]): VehicleWithJob[] {
  return vehicles
    .filter(v => v.job?.isActive && v.job.steps?.length)
    .map(v => ({
      code: v.code,
      start: v.startPos,
      drop: v.job?.steps.find(s => s.action === 'drop')?.coordinate || v.job?.steps.at(-1)?.coordinate || v.startPos,
      job: {
        cartons: (v.job?.cartons || []).map(c => ({ id: c.id, shelfOrder: 0, coordinate: { x: 0, y: 0, z: 0 } })),
      },
      path: (v.job?.steps || []).map(s => ({
        x: s.coordinate.x,
        y: s.coordinate.y,
        action: s.action,
        pickPos: s.pickPos || undefined,
      })),
      conflicts: v.job?.conflicts || [],
    }));
}

export const api = {
  getStoredSession: storedSession,
  saveSession,
  clearSession,
  login: (username: string, password: string) => json<AuthSession>('/auth/login', 'POST', { username, password }),
  register: (username: string, password: string, fullName: string) => json<AuthSession>('/auth/register', 'POST', { username, password, fullName }),
  layouts: () => request<Record<string, unknown>[]>('/warehouse/layouts').then(r => r.map(mapLayoutSummary)),
  layout: (id: string) => request<Record<string, unknown>>(`/warehouse/layouts/${id}`).then(mapLayoutRecord),
  createLayoutRecord: (layout: LayoutData, blocks: BlockData[], name = 'Frontend Layout') => json<Record<string, unknown>>('/warehouse/layouts', 'POST', {
    name,
    matrix: layout.matrix,
    vehicleStartPos: layout.vehicleStartPos,
    vehicleDropPos: layout.vehicleDropPos,
    vehicleAreaWidth: layout.vehicleAreaWidth,
    vehicleAreaHeight: layout.vehicleAreaHeight,
    vehicleCellMovingTime: layout.vehicleCellMovingTime || 1,
    vehiclePickingTime: layout.vehiclePickingTime || 5,
    blocks: blocks.map(b => ({ ...b, direction: b.direction.toUpperCase() })),
  }).then(mapLayoutRecord),
  createLayout: (layout: LayoutData, blocks: BlockData[], name = 'Frontend Layout') => json<Record<string, unknown>>('/warehouse/layouts', 'POST', {
    name,
    matrix: layout.matrix,
    vehicleStartPos: layout.vehicleStartPos,
    vehicleDropPos: layout.vehicleDropPos,
    vehicleAreaWidth: layout.vehicleAreaWidth,
    vehicleAreaHeight: layout.vehicleAreaHeight,
    vehicleCellMovingTime: layout.vehicleCellMovingTime || 1,
    vehiclePickingTime: layout.vehiclePickingTime || 5,
    blocks: blocks.map(b => ({ ...b, direction: b.direction.toUpperCase() })),
  }).then(mapLayout),
  uploadLayout: (file: File, name?: string) => {
    const form = new FormData();
    form.append('file', file);
    const path = name ? `/warehouse/layouts/upload?name=${encodeURIComponent(name)}` : '/warehouse/layouts/upload';
    return request<Record<string, unknown>>(path, { method: 'POST', body: form }).then(mapLayout);
  },
  blocks: (layoutId: string) => request<Record<string, unknown>[]>(`/warehouse/layouts/${layoutId}/blocks`).then(r => r.map(mapBlock)),
  setupBlocks: (layoutId: string, blocks: BlockData[]) => json<Record<string, unknown>[]>(`/warehouse/layouts/${layoutId}/blocks/setup`, 'POST', {
    blocks: blocks.map(b => ({ ...b, direction: b.direction.toUpperCase() })),
  }).then(r => r.map(mapBlock)),
  products: () => request<PaginatedResponse<Record<string, unknown>>>('/inventory/products?page=1&size=500').then(r => r.data.map(mapProduct)),
  createProduct: (product: Omit<Product, 'id'>) => json<Record<string, unknown>>('/inventory/products', 'POST', product).then(mapProduct),
  updateProduct: (id: string, product: Partial<Product>) => json<Record<string, unknown>>(`/inventory/products/${id}`, 'PATCH', product).then(mapProduct),
  deleteProduct: (id: string) => request<void>(`/inventory/products/${id}`, { method: 'DELETE' }),
  importProducts: (products: Product[]) => json<Record<string, unknown>[]>('/inventory/products/import', 'POST', products.map(({ sku, name, quantity }) => ({ sku, name, quantity }))).then(r => r.map(mapProduct)),
  cartons: (layoutId?: string) => request<Record<string, unknown>[]>(withLayoutQuery('/inventory/cartons', layoutId)).then(r => r.map(mapCarton)),
  cartonsBySku: (sku: string) => request<Record<string, unknown>[]>(`/inventory/cartons/by-sku/${encodeURIComponent(sku)}`).then(r => r.map(mapCarton)),
  createCarton: (carton: Omit<Carton, 'id'>) => json<Record<string, unknown>>('/inventory/cartons', 'POST', carton).then(mapCarton),
  updateCarton: (id: string, carton: Partial<Carton>) => json<Record<string, unknown>>(`/inventory/cartons/${id}`, 'PATCH', carton).then(mapCarton),
  deleteCarton: (id: string) => request<void>(`/inventory/cartons/${id}`, { method: 'DELETE' }),
  importCartons: (cartons: Carton[]) => json<Record<string, unknown>[]>('/inventory/cartons/import', 'POST', cartons.map(({ sku, quantity, blockOrder, shelfOrder, cellOrder, cellLevel, coordinate, layoutId }) => ({
    sku, quantity, blockOrder, shelfOrder, cellOrder, cellLevel, coordinate, layoutId,
  }))).then(r => r.map(mapCarton)),
  orders: () => request<PaginatedResponse<Record<string, unknown>>>('/orders?page=1&size=500').then(r => r.data.map(mapOrder)),
  pendingOrders: () => request<Record<string, unknown>[]>('/orders/pending').then(r => r.map(mapOrder)),
  createOrder: (orderlines: Order['orderlines'], layoutId: string) => json<Record<string, unknown>>('/orders', 'POST', { arrivalTime: new Date().toISOString(), layoutId, orderlines }).then(mapOrder),
  deleteOrder: (id: string) => request<void>(`/orders/${id}`, { method: 'DELETE' }),
  importOrders: (orders: Order[], layoutId: string) => json<Record<string, unknown>[]>('/orders/import', 'POST', orders.map(o => ({ arrivalTime: o.arrivalTime, layoutId, orderlines: o.orderlines }))).then(r => r.map(mapOrder)),
  vehicles: (layoutId: string) => request<Record<string, unknown>[]>(withLayoutQuery('/vehicle/list', layoutId)).then(r => r.map(mapVehicle)),
  createVehicle: (vehicle: Pick<VehicleData, 'code' | 'startPos'>, layoutId?: string) =>
    json<Record<string, unknown>>('/vehicle', 'POST', layoutId ? { ...vehicle, layoutId } : vehicle).then(mapVehicle),
  updateVehicle: (id: string, vehicle: Partial<VehicleData>, layoutId?: string) =>
    json<Record<string, unknown>>(`/vehicle/${id}`, 'PUT', layoutId ? { ...vehicle, layoutId } : vehicle).then(mapVehicle),
  deleteVehicle: (id: string) => request<void>(`/vehicle/${id}`, { method: 'DELETE' }),
  uploadVehicles: (file: File, layoutId?: string) => {
    const form = new FormData();
    form.append('file', file);
    return request<Record<string, unknown>[]>(withLayoutQuery('/vehicle/upload-vehicles', layoutId), { method: 'POST', body: form }).then(r => r.map(mapVehicle));
  },
  updatePickProgress: (layoutId: string, vehicleCode: string, cartonId: string) => json<Record<string, unknown>>('/vehicle/update-pick-progress', 'POST', { layoutId, vehicleCode, cartonId }),
  finishJob: (layoutId: string, vehicleCode: string) => request<void>(`/vehicle/layouts/${layoutId}/finish-job/${vehicleCode}`, { method: 'POST' }),
  waves: () => request<Record<string, unknown>[]>('/waves').then(r => r.map(mapWave)),
  createWave: (orderIds: string[], vehicleIds: string[]) => json<Record<string, unknown>>('/waves', 'POST', { orderIds, vehicleIds }).then(mapWave),
  overrideWave: (id: string, orderIds: string[], vehicleIds: string[]) => json<Record<string, unknown>>(`/waves/${id}`, 'PATCH', { orderIds, vehicleIds }).then(mapWave),
  previewWave: async (id: string) => {
    const generated = await request<BackendJobsPreview>(`/waves/${id}/preview-plan`, { method: 'POST' });
    const stored = await request<BackendJobsPreview[]>(`/waves/${id}/preview-plan`);
    const activeWithJobs = stored.find(p => p.active && p.algoDetails?.some(a => (a.jobs || []).length > 0));
    return mapPreview(activeWithJobs || generated);
  },
  getWavePreviews: (id: string) => request<BackendJobsPreview[]>(`/waves/${id}/preview-plan`).then(r => r.find(p => p.active) ? mapPreview(r.find(p => p.active) as BackendJobsPreview) : null),
  startPicking: (id: string, algo: string) => json<Record<string, unknown>>(`/waves/${id}/start-picking`, 'POST', { algo }),
  cancelWave: (id: string) => request<void>(`/waves/${id}/cancel`, { method: 'POST' }),
  schedulerPolicy: () => request<SchedulerPolicy>('/scheduler/policies'),
  saveSchedulerPolicy: (policy: SchedulerPolicy) => json<SchedulerPolicy>('/scheduler/policies', 'POST', policy),
  runScheduler: () => request<{ scheduled: boolean; message: string; wave?: Record<string, unknown> }>('/scheduler/run', { method: 'POST' }),
};

export type { AuthUser } from '../types';
