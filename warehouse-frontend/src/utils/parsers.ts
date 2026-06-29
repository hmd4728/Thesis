import type { LayoutData, BlockData, Order, VehicleData, Product, Carton } from '../types';
import * as XLSX from 'xlsx';
import Papa from 'papaparse';
import { computeCartonCoordinate } from './coordinates';

export function parseLayoutMatrix(text: string): LayoutData {
  const lines = text.trim().split('\n');
  let startPos = { x: 0, y: 0 };
  let dropPos = { x: 0, y: 0 };
  let vehicleAreaWidth = 6;
  let vehicleAreaHeight = 6;
  const matrixLines: string[] = [];

  for (const line of lines) {
    const trimmed = line.trim();
    if (!trimmed) continue;
    if (trimmed.startsWith('startPos:')) {
      const parts = trimmed.replace('startPos:', '').trim().split('-').map(Number);
      startPos = { x: parts[0], y: parts[1] };
    } else if (trimmed.startsWith('dropPos:')) {
      const parts = trimmed.replace('dropPos:', '').trim().split('-').map(Number);
      dropPos = { x: parts[0], y: parts[1] };
    } else if (trimmed.startsWith('vehicleAreaWidth:')) {
      vehicleAreaWidth = parseInt(trimmed.replace('vehicleAreaWidth:', '').trim());
    } else if (trimmed.startsWith('vehicleAreaHeight:')) {
      vehicleAreaHeight = parseInt(trimmed.replace('vehicleAreaHeight:', '').trim());
    } else if (/^[0-9xXyY\s]+$/.test(trimmed)) {
      matrixLines.push(trimmed);
    }
  }

  const matrix = matrixLines.map(line => line.split(/\s+/));

  return { matrix, vehicleStartPos: startPos, vehicleDropPos: dropPos, vehicleAreaWidth, vehicleAreaHeight };
}



export function parseOrders(json: string): Order[] {
  const data = JSON.parse(json);
  return data.map((o: Record<string, unknown>, i: number) => ({
    id: (o._id as string) || `ORD-${String(i + 1).padStart(3, '0')}`,
    arrivalTime: o.arrivalTime as string,
    status: (o.status as string) || 'pending',
    waveId: (o.waveId as string) || null,
    orderlines: o.orderlines as { sku: string; quantity: number }[],
  }));
}

export interface VehicleStartArea {
  startPos: { x: number; y: number };
  width: number;
  height: number;
}

export function parseVehicles(json: string, depotArea?: VehicleStartArea): VehicleData[] {
  const data = JSON.parse(json);
  let unassignedIdx = 0;

  return data.map((v: Record<string, unknown>) => {
    let startPos = { x: 0, y: 0 };

    if (v.startPos) {
      const sp = v.startPos as { x: number; y: number };
      startPos = { x: sp.x, y: sp.y };
    } else if (depotArea) {
      const col = unassignedIdx % depotArea.width;
      const row = Math.floor(unassignedIdx / depotArea.width) % depotArea.height;
      startPos = {
        x: depotArea.startPos.x + col,
        y: depotArea.startPos.y + row,
      };
      unassignedIdx++;
    }

    return {
      code: v.code as string,
      startPos,
      status: 'idle' as const,
    };
  });
}

export function parseProducts(text: string): Product[] {
  const lines = text.trim().split('\n');
  const products: Product[] = [];
  for (let i = 1; i < lines.length; i++) {
    const parts = lines[i].split('|');
    if (parts.length >= 4 && parts[0] !== 'none') {
      products.push({
        id: `prod-${i}`,
        name: parts[0].trim(),
        sku: parts[1].trim(),
        quantity: parseInt(parts[3].trim()) || 0,
      });
    }
  }
  return products;
}

export function parseCartonsJson(json: string): Carton[] {
  const data = JSON.parse(json);
  return data.map((c: Record<string, unknown>, i: number) => ({
    id: (c._id as string) || `carton-${i + 1}`,
    sku: c.sku as string,
    quantity: c.quantity as number,
    blockOrder: c.blockOrder as number,
    shelfOrder: c.shelfOrder as number,
    cellOrder: c.cellOrder as number,
    cellLevel: c.cellLevel as number,
    coordinate: c.coordinate as { x: number; y: number; z: number },
  }));
}


export function parseProductsXlsx(buffer: ArrayBuffer): Product[] {
  const workbook = XLSX.read(buffer, { type: 'array' });
  const sheet = workbook.Sheets[workbook.SheetNames[0]];
  const rows = XLSX.utils.sheet_to_json<Record<string, unknown>>(sheet, {
    header: ['name', 'quantity', 'sku'],
    defval: null,
    raw: true,
    range: 1,
  });

  return rows
    .filter(r => r.name && r.sku)
    .map((r, i) => ({
      id: `prod-${i + 1}`,
      name: String(r.name),
      sku: String(r.sku),
      quantity: Number(r.quantity) || 0,
    }));
}

export function parseCartonsXlsx(buffer: ArrayBuffer, blocks: BlockData[]): Carton[] {
  const workbook = XLSX.read(buffer, { type: 'array' });
  const sheet = workbook.Sheets[workbook.SheetNames[0]];
  const rows = XLSX.utils.sheet_to_json<Record<string, unknown>>(sheet, {
    header: ['sku', 'quantity', 'blockOrder', 'shelfOrder', 'cellOrder', 'cellLevel'],
    defval: null,
    raw: true,
    range: 1,
  });

  return rows
    .filter(r => r.sku && r.blockOrder != null)
    .map((r, i) => {
      const carton = {
        blockOrder: Number(r.blockOrder),
        shelfOrder: Number(r.shelfOrder),
        cellOrder: Number(r.cellOrder),
        cellLevel: Number(r.cellLevel),
      };
      return {
        id: `carton-${i + 1}`,
        sku: String(r.sku),
        quantity: Number(r.quantity) || 0,
        ...carton,
        coordinate: computeCartonCoordinate(carton, blocks),
      };
    });
}


export function parseProductsCsv(text: string): Product[] {
  const result = Papa.parse<Record<string, string>>(text, { header: true, skipEmptyLines: true });
  return result.data
    .filter(r => r.name && r.sku)
    .map((r, i) => ({
      id: `prod-${i + 1}`,
      name: r.name.trim(),
      sku: r.sku.trim(),
      quantity: Number(r.quantity) || 0,
    }));
}

export function parseCartonsCsv(text: string, blocks: BlockData[]): Carton[] {
  const result = Papa.parse<Record<string, string>>(text, { header: true, skipEmptyLines: true });
  return result.data
    .filter(r => r.sku && r.blockOrder)
    .map((r, i) => {
      const carton = {
        blockOrder: Number(r.blockOrder),
        shelfOrder: Number(r.shelfOrder),
        cellOrder: Number(r.cellOrder),
        cellLevel: Number(r.cellLevel),
      };
      return {
        id: `carton-${i + 1}`,
        sku: r.sku.trim(),
        quantity: Number(r.quantity) || 0,
        ...carton,
        coordinate: computeCartonCoordinate(carton, blocks),
      };
    });
}
