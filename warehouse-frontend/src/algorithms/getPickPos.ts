import type { AlgoCarton } from '../types';

export const getPickPos = (carton: AlgoCarton) => {
  if (carton.shelfOrder % 2 === 1) {
    return { x: carton.coordinate.x - 1, y: carton.coordinate.y };
  }
  return { x: carton.coordinate.x + 1, y: carton.coordinate.y };
};
