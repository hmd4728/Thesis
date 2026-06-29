import type { LayoutData, BlockData } from '../types';

export interface LayoutConfig {
  gridCols: number;
  gridRows: number;
  blockRows: number;
  blockCols: number;
  shelvesPerBlock: number;
  cellsPerShelf: number;
  aisleWidth: number;
  startX: number;
  startY: number;
  startWidth: number;
  startHeight: number;
  dropX: number;
  dropY: number;
  dropWidth: number;
  dropHeight: number;
}

export const DEFAULT_LAYOUT_CONFIG: LayoutConfig = {
  gridCols: 84,
  gridRows: 42,
  blockRows: 2,
  blockCols: 4,
  shelvesPerBlock: 12,
  cellsPerShelf: 10,
  aisleWidth: 3,
  startX: 2,
  startY: 36,
  startWidth: 6,
  startHeight: 6,
  dropX: 72,
  dropY: 34,
  dropWidth: 10,
  dropHeight: 6,
};

export function generateLayoutFromConfig(config: LayoutConfig): { layout: LayoutData; blocks: BlockData[] } {
  const { gridCols, gridRows, blockRows, blockCols, shelvesPerBlock, cellsPerShelf,
    aisleWidth, startX, startY, startWidth, startHeight, dropX, dropY, dropWidth, dropHeight } = config;

  const matrix: string[][] = Array.from({ length: gridRows }, () =>
    Array.from({ length: gridCols }, () => '0'),
  );

  const blocks: BlockData[] = [];
  let blockOrder = 1;

  // Each shelf pair occupies 2 columns (6 6) plus 1 aisle (0), so width per pair = 3
  // shelvesPerBlock shelves = shelvesPerBlock/2 pairs -> blockWidth = (shelvesPerBlock/2)*3 - 1
  const pairsPerBlock = Math.ceil(shelvesPerBlock / 2);
  const blockWidth = pairsPerBlock * 3 - 1;
  const blockHeight = cellsPerShelf;

  for (let br = 0; br < blockRows; br++) {
    for (let bc = 0; bc < blockCols; bc++) {
      const rootX = 2 + bc * (blockWidth + aisleWidth);
      const rootY = 2 + br * (blockHeight + aisleWidth + 1);

      if (rootX + blockWidth > gridCols - 1 || rootY + blockHeight > gridRows - 1) continue;

      blocks.push({
        rootXCoordinate: rootX,
        rootYCoordinate: rootY,
        direction: 'vertical',
        numberOfShelf: shelvesPerBlock,
        blockOrder,
      });

      for (let cell = 0; cell < cellsPerShelf; cell++) {
        for (let pair = 0; pair < pairsPerBlock; pair++) {
          const col1 = rootX + pair * 3;
          const col2 = col1 + 1;
          const row = rootY + cell;
          if (col1 < gridCols && row < gridRows) matrix[row][col1] = '6';
          if (col2 < gridCols && row < gridRows) matrix[row][col2] = '6';
        }
      }

      blockOrder++;
    }
  }

  for (let dy = 0; dy < startHeight; dy++) {
    for (let dx = 0; dx < startWidth; dx++) {
      const r = startY + dy;
      const c = startX + dx;
      if (r >= 0 && r < gridRows && c >= 0 && c < gridCols) {
        matrix[r][c] = 'x';
      }
    }
  }

  for (let dy = 0; dy < dropHeight; dy++) {
    for (let dx = 0; dx < dropWidth; dx++) {
      const r = dropY + dy;
      const c = dropX + dx;
      if (r >= 0 && r < gridRows && c >= 0 && c < gridCols) {
        matrix[r][c] = 'y';
      }
    }
  }

  // dropPos points to the walkable cell adjacent to the drop zone
  const vehicleDropPos = { x: dropX - 1, y: dropY };

  return {
    layout: {
      matrix,
      vehicleStartPos: { x: startX, y: startY },
      vehicleDropPos,
      vehicleAreaWidth: startWidth,
      vehicleAreaHeight: startHeight,
    },
    blocks,
  };
}
