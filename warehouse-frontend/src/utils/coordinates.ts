import type { BlockData, XyzCoordinate } from '../types';

export function computeCartonCoordinate(
  carton: { blockOrder: number; shelfOrder: number; cellOrder: number; cellLevel: number },
  blocks: BlockData[],
): XyzCoordinate {
  const block = blocks.find(b => b.blockOrder === carton.blockOrder);
  if (!block) throw new Error(`Block with order ${carton.blockOrder} not found`);

  const x = carton.shelfOrder % 2 !== 0
    ? (3 * carton.shelfOrder - 3) / 2 + block.rootXCoordinate
    : (3 * carton.shelfOrder - 4) / 2 + block.rootXCoordinate;
  const y = block.rootYCoordinate + carton.cellOrder - 1;
  const z = carton.cellLevel;

  return { x, y, z };
}

export function inferBlocksFromMatrix(matrix: string[][]): BlockData[] {
  const rows = matrix.length;
  const cols = matrix[0]?.length ?? 0;
  if (rows === 0 || cols === 0) return [];

  const visited = Array.from({ length: rows }, () => new Int32Array(cols).fill(-1));
  const regions: { minX: number; minY: number; maxX: number; maxY: number; shelfCols: Set<number> }[] = [];

  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      if (matrix[r][c] !== '6' || visited[r][c] >= 0) continue;

      const queue: [number, number][] = [[r, c]];
      const region = { minX: c, minY: r, maxX: c, maxY: r, shelfCols: new Set<number>([c]) };
      visited[r][c] = regions.length;

      while (queue.length > 0) {
        const [cr, cc] = queue.shift()!;
        for (const [dr, dc] of [[0, 1], [0, -1], [1, 0], [-1, 0]] as const) {
          const nr = cr + dr;
          const nc = cc + dc;
          if (nr < 0 || nr >= rows || nc < 0 || nc >= cols || visited[nr][nc] >= 0) continue;
          if (matrix[nr][nc] === '6') {
            visited[nr][nc] = regions.length;
            region.minX = Math.min(region.minX, nc);
            region.maxX = Math.max(region.maxX, nc);
            region.minY = Math.min(region.minY, nr);
            region.maxY = Math.max(region.maxY, nr);
            region.shelfCols.add(nc);
            queue.push([nr, nc]);
          }
          // Bridge single-aisle gap between shelf pairs (6,6,0,6,6 pattern)
          if (matrix[nr][nc] === '0' && dc !== 0) {
            const nc2 = nc + dc;
            if (nc2 >= 0 && nc2 < cols && matrix[nr][nc2] === '6' && visited[nr][nc2] < 0) {
              visited[nr][nc2] = regions.length;
              region.minX = Math.min(region.minX, nc2);
              region.maxX = Math.max(region.maxX, nc2);
              region.minY = Math.min(region.minY, nr);
              region.maxY = Math.max(region.maxY, nr);
              region.shelfCols.add(nc2);
              queue.push([nr, nc2]);
            }
          }
        }
      }
      regions.push(region);
    }
  }

  regions.sort((a, b) => a.minY - b.minY || a.minX - b.minX);

  return regions.map((b, i) => ({
    rootXCoordinate: b.minX,
    rootYCoordinate: b.minY,
    direction: (b.maxX - b.minX) < (b.maxY - b.minY) ? 'horizontal' as const : 'vertical' as const,
    numberOfShelf: b.shelfCols.size,
    blockOrder: i + 1,
  }));
}
