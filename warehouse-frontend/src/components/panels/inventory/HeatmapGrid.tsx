import { useRef, useEffect, useMemo, useState, useCallback } from 'react';
import type { Carton, LayoutData } from '../../../types';

interface Props {
  cartons: Carton[];
  layout: LayoutData | null;
}

interface TooltipInfo {
  x: number;
  y: number;
  row: number;
  col: number;
  count: number;
  totalQty: number;
}

function intensityToColor(t: number): string {
  if (t === 0) return '#e8ecf1';
  const r = Math.round(224 - t * 125);
  const g = Math.round(231 - t * 140);
  const b = Math.round(246 - t * 5);
  return `rgb(${r}, ${g}, ${b})`;
}

export function HeatmapGrid({ cartons, layout }: Props) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const [tooltip, setTooltip] = useState<TooltipInfo | null>(null);
  const [dimensions, setDimensions] = useState({ width: 0, height: 0 });

  useEffect(() => {
    if (!containerRef.current) return;
    const { width, height } = containerRef.current.getBoundingClientRect();
    if (width > 0 && height > 0) setDimensions({ width, height });
    const observer = new ResizeObserver(entries => {
      const { width, height } = entries[0].contentRect;
      setDimensions({ width, height });
    });
    observer.observe(containerRef.current);
    return () => observer.disconnect();
  }, []);

  const gridData = useMemo(() => {
    if (!layout?.matrix?.length) return null;
    const rows = layout.matrix.length;
    const cols = layout.matrix[0]?.length ?? 0;
    if (rows === 0 || cols === 0) return null;

    const density = Array.from({ length: rows }, () => new Float32Array(cols));
    const qty = Array.from({ length: rows }, () => new Float32Array(cols));

    for (const c of cartons) {
      const col = Math.round(c.coordinate.x);
      const row = Math.round(c.coordinate.y);
      if (row >= 0 && row < rows && col >= 0 && col < cols) {
        density[row][col] += 1;
        qty[row][col] += c.quantity;
      }
    }

    let maxDensity = 0;
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        if (density[r][c] > maxDensity) maxDensity = density[r][c];
      }
    }

    return { density, qty, rows, cols, maxDensity };
  }, [cartons, layout]);

  const cellSize = useMemo(() => {
    if (!gridData || dimensions.width === 0 || dimensions.height === 0) return 0;
    const padding = 16;
    return Math.min(
      (dimensions.width - padding) / gridData.cols,
      (dimensions.height - padding) / gridData.rows,
      50
    );
  }, [gridData, dimensions]);

  useEffect(() => {
    if (!canvasRef.current || !gridData || !layout || cellSize === 0) return;
    const ctx = canvasRef.current.getContext('2d');
    if (!ctx) return;

    const { density, rows, cols, maxDensity } = gridData;
    const w = cols * cellSize;
    const h = rows * cellSize;

    canvasRef.current.width = w * window.devicePixelRatio;
    canvasRef.current.height = h * window.devicePixelRatio;
    canvasRef.current.style.width = `${w}px`;
    canvasRef.current.style.height = `${h}px`;
    ctx.scale(window.devicePixelRatio, window.devicePixelRatio);

    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const x = c * cellSize;
        const y = r * cellSize;
        const cellType = layout.matrix[r]?.[c];

        if (cellType === '6' || cellType === '7') {
          const t = maxDensity > 0 ? density[r][c] / maxDensity : 0;
          ctx.fillStyle = intensityToColor(t);
        } else if (cellType === '0') {
          ctx.fillStyle = '#f8fafc';
        } else if (cellType === '2' || cellType === '3') {
          ctx.fillStyle = '#dbeafe';
        } else {
          ctx.fillStyle = '#f1f5f9';
        }

        ctx.fillRect(x, y, cellSize - 0.5, cellSize - 0.5);

        if (density[r][c] > 0) {
          const fontSize = Math.max(7, cellSize * 0.35);
          ctx.fillStyle = density[r][c] / maxDensity > 0.5 ? '#fff' : '#334155';
          ctx.font = `bold ${fontSize}px system-ui, sans-serif`;
          ctx.textAlign = 'center';
          ctx.textBaseline = 'middle';
          ctx.fillText(
            String(Math.round(density[r][c])),
            x + cellSize / 2,
            y + cellSize / 2
          );
        }
      }
    }
  }, [gridData, layout, cellSize]);

  const handleMouseMove = useCallback(
    (e: React.MouseEvent<HTMLCanvasElement>) => {
      if (!canvasRef.current || !gridData || cellSize === 0) return;
      const rect = canvasRef.current.getBoundingClientRect();
      const mx = e.clientX - rect.left;
      const my = e.clientY - rect.top;
      const col = Math.floor(mx / cellSize);
      const row = Math.floor(my / cellSize);

      if (row >= 0 && row < gridData.rows && col >= 0 && col < gridData.cols && gridData.density[row][col] > 0) {
        setTooltip({
          x: e.clientX,
          y: e.clientY,
          row,
          col,
          count: gridData.density[row][col],
          totalQty: gridData.qty[row][col],
        });
      } else {
        setTooltip(null);
      }
    },
    [gridData, cellSize]
  );

  const noLayout = !layout?.matrix?.length;
  const noCartons = !noLayout && cartons.length === 0;
  const showCanvas = !noLayout && !noCartons;

  return (
    <div ref={containerRef} className="h-full flex items-center justify-center p-4 bg-slate-50 relative">
      {noLayout && (
        <span className="text-slate-400 text-sm">Select a layout from the filter to view the heatmap</span>
      )}
      {noCartons && (
        <span className="text-slate-400 text-sm">No cartons found for this product in the selected layout</span>
      )}
      {showCanvas && (
        <canvas
          ref={canvasRef}
          className="border border-slate-200 rounded-lg"
          onMouseMove={handleMouseMove}
          onMouseLeave={() => setTooltip(null)}
        />
      )}
      {tooltip && (
        <div
          className="fixed z-50 bg-slate-800 text-white text-xs rounded-md px-2.5 py-1.5 pointer-events-none shadow-lg"
          style={{ left: tooltip.x + 12, top: tooltip.y - 10 }}
        >
          <div>Cell ({tooltip.col}, {tooltip.row})</div>
          <div>{tooltip.count} carton{tooltip.count !== 1 ? 's' : ''} / {tooltip.totalQty} units</div>
        </div>
      )}
      {showCanvas && (
        <div className="absolute bottom-4 right-4 bg-white/90 backdrop-blur rounded-lg px-3 py-2 text-xs text-slate-600 shadow-sm border border-slate-200">
          <div className="font-medium mb-1">Density</div>
          <div className="flex items-center gap-1">
            <span className="inline-block w-3 h-3 rounded" style={{ backgroundColor: intensityToColor(0) }} />
            <span>None</span>
            <span className="inline-block w-3 h-3 rounded ml-2" style={{ backgroundColor: intensityToColor(0.5) }} />
            <span>Med</span>
            <span className="inline-block w-3 h-3 rounded ml-2" style={{ backgroundColor: intensityToColor(1) }} />
            <span>High</span>
          </div>
        </div>
      )}
    </div>
  );
}
