import type { BlockData, Order, VehicleData, Product, Carton } from '../types';

export const DEMO_MATRIX_TEXT = `startPos: 2-36
dropPos: 71-34
vehicleAreaWidth: 6
vehicleAreaHeight: 6

0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0 0 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 6 6 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 x x x x x x 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 x x x x x x 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 x x x x x x 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 x x x x x x 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0
0 0 x x x x x x 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 y y y y y y y y y y 0 0`;

export const DEMO_BLOCKS: BlockData[] = [
  { rootXCoordinate: 2, rootYCoordinate: 2, direction: 'vertical', numberOfShelf: 12, blockOrder: 1 },
  { rootXCoordinate: 23, rootYCoordinate: 2, direction: 'vertical', numberOfShelf: 12, blockOrder: 2 },
  { rootXCoordinate: 44, rootYCoordinate: 2, direction: 'vertical', numberOfShelf: 12, blockOrder: 3 },
  { rootXCoordinate: 65, rootYCoordinate: 2, direction: 'vertical', numberOfShelf: 12, blockOrder: 4 },
  { rootXCoordinate: 2, rootYCoordinate: 16, direction: 'vertical', numberOfShelf: 12, blockOrder: 5 },
  { rootXCoordinate: 23, rootYCoordinate: 16, direction: 'vertical', numberOfShelf: 12, blockOrder: 6 },
  { rootXCoordinate: 44, rootYCoordinate: 16, direction: 'vertical', numberOfShelf: 12, blockOrder: 7 },
  { rootXCoordinate: 65, rootYCoordinate: 16, direction: 'vertical', numberOfShelf: 12, blockOrder: 8 },
];

export const DEMO_VEHICLES: VehicleData[] = [
  { code: 'VE0001', startPos: { x: 2, y: 36 }, status: 'idle' },
  { code: 'VE0002', startPos: { x: 3, y: 36 }, status: 'idle' },
  { code: 'VE0003', startPos: { x: 4, y: 36 }, status: 'idle' },
  { code: 'VE0004', startPos: { x: 5, y: 36 }, status: 'idle' },
  { code: 'VE0005', startPos: { x: 6, y: 36 }, status: 'idle' },
  { code: 'VE0006', startPos: { x: 7, y: 36 }, status: 'idle' },
];

export const DEMO_ORDERS: Order[] = [
  { id: 'ORD-001', arrivalTime: '2025-06-29T08:14:27.738Z', status: 'pending', waveId: null, orderlines: [{ sku: 'sku-001', quantity: 2 }, { sku: 'sku-013', quantity: 1 }, { sku: 'sku-025', quantity: 3 }] },
  { id: 'ORD-002', arrivalTime: '2025-06-29T08:14:27.738Z', status: 'pending', waveId: null, orderlines: [{ sku: 'sku-037', quantity: 1 }, { sku: 'sku-049', quantity: 2 }, { sku: 'sku-061', quantity: 1 }] },
  { id: 'ORD-003', arrivalTime: '2025-06-29T08:15:00.000Z', status: 'pending', waveId: null, orderlines: [{ sku: 'sku-003', quantity: 2 }, { sku: 'sku-015', quantity: 1 }] },
  { id: 'ORD-004', arrivalTime: '2025-06-29T08:15:00.000Z', status: 'pending', waveId: null, orderlines: [{ sku: 'sku-073', quantity: 1 }, { sku: 'sku-085', quantity: 3 }, { sku: 'sku-002', quantity: 2 }] },
  { id: 'ORD-005', arrivalTime: '2025-06-29T08:16:00.000Z', status: 'pending', waveId: null, orderlines: [{ sku: 'sku-014', quantity: 1 }, { sku: 'sku-026', quantity: 2 }] },
];

const PRODUCT_NAMES = [
  'Electronics A', 'Electronics B', 'Fashion Item C', 'Food Pack D', 'Cosmetics E',
  'Household F', 'Sports G', 'Books H', 'Toys I', 'Office J', 'Tools K', 'Garden L',
];

export function generateDemoProductsAndCartons(blocks: BlockData[]): { products: Product[]; cartons: Carton[] } {
  const products: Product[] = [];
  const cartons: Carton[] = [];
  let skuIdx = 1;
  let cartonId = 1;

  for (const block of blocks) {
    for (let shelf = 1; shelf <= block.numberOfShelf; shelf++) {
      const sku = `sku-${String(skuIdx).padStart(3, '0')}`;
      const name = PRODUCT_NAMES[(skuIdx - 1) % PRODUCT_NAMES.length] + ` ${skuIdx}`;

      if (!products.find(p => p.sku === sku)) {
        products.push({ id: `prod-${skuIdx}`, name, sku, quantity: 20 });
      }

      const cellCount = 5;
      for (let cell = 1; cell <= cellCount; cell++) {
        const levels = 1 + Math.floor(Math.random() * 3);
        for (let level = 1; level <= levels; level++) {
          let x: number;
          if (shelf % 2 !== 0) {
            x = (3 * shelf - 3) / 2 + block.rootXCoordinate;
          } else {
            x = (3 * shelf - 4) / 2 + block.rootXCoordinate;
          }
          const y = block.rootYCoordinate + cell - 1;

          cartons.push({
            id: `carton-${cartonId++}`,
            sku,
            quantity: 1 + Math.floor(Math.random() * 10),
            blockOrder: block.blockOrder,
            shelfOrder: shelf,
            cellOrder: cell,
            cellLevel: level,
            coordinate: { x, y, z: level },
          });
        }
      }
      skuIdx++;
    }
  }

  return { products, cartons };
}
