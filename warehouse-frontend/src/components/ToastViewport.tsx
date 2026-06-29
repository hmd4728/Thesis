import { useEffect } from 'react';
import { AlertTriangle, CheckCircle2, Info, X } from 'lucide-react';
import { useStore } from '../store/useStore';
import type { ToastMessage } from '../types';

const TOAST_STYLES = {
  success: {
    icon: <CheckCircle2 size={16} />,
    className: 'border-emerald-200 bg-emerald-50 text-emerald-800',
    iconClassName: 'text-emerald-600',
  },
  error: {
    icon: <AlertTriangle size={16} />,
    className: 'border-red-200 bg-red-50 text-red-800',
    iconClassName: 'text-red-600',
  },
  info: {
    icon: <Info size={16} />,
    className: 'border-sky-200 bg-sky-50 text-sky-800',
    iconClassName: 'text-sky-600',
  },
};

function ToastItem({ toast }: { toast: ToastMessage }) {
  const removeToast = useStore(s => s.removeToast);
  const style = TOAST_STYLES[toast.type];

  useEffect(() => {
    const timer = window.setTimeout(() => removeToast(toast.id), toast.duration);
    return () => window.clearTimeout(timer);
  }, [removeToast, toast.duration, toast.id]);

  return (
    <div className={`pointer-events-auto flex w-80 items-start gap-2 rounded-lg border px-3 py-2 text-xs shadow-lg backdrop-blur ${style.className}`}>
      <span className={`mt-0.5 shrink-0 ${style.iconClassName}`}>{style.icon}</span>
      <span className="min-w-0 flex-1 leading-5">{toast.message}</span>
      <button
        type="button"
        onClick={() => removeToast(toast.id)}
        className="rounded p-0.5 opacity-60 hover:bg-white/60 hover:opacity-100"
        aria-label="Dismiss notification"
      >
        <X size={14} />
      </button>
    </div>
  );
}

export function ToastViewport() {
  const toasts = useStore(s => s.toasts);

  if (toasts.length === 0) return null;

  return (
    <div className="pointer-events-none fixed bottom-4 right-4 z-50 flex flex-col gap-2">
      {toasts.map(t => <ToastItem key={t.id} toast={t} />)}
    </div>
  );
}
