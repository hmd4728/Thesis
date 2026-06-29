import { useStore } from '../store/useStore';
import type { ToastType } from '../types';

function push(type: ToastType, message: string) {
  useStore.getState().addToast({ type, message });
}

export const toast = {
  success: (message: string) => push('success', message),
  error: (message: string) => push('error', message),
  info: (message: string) => push('info', message),
};

export function errorText(error: unknown): string {
  return error instanceof Error ? error.message : String(error);
}
