import { useCallback, useSyncExternalStore } from 'react';

const KEY = 'lamplight-editor-font-size';
const EVENT = 'lamplight-editor-font-size';
export const FONT_MIN = 10;
export const FONT_MAX = 22;
export const FONT_DEFAULT = 13;

const clamp = (n: number) => Math.min(FONT_MAX, Math.max(FONT_MIN, Math.round(n)));

function read(): number {
  try {
    const raw = Number(localStorage.getItem(KEY));
    return Number.isFinite(raw) && raw > 0 ? clamp(raw) : FONT_DEFAULT;
  } catch {
    return FONT_DEFAULT;
  }
}

function subscribe(cb: () => void) {
  window.addEventListener(EVENT, cb);
  window.addEventListener('storage', cb);
  return () => {
    window.removeEventListener(EVENT, cb);
    window.removeEventListener('storage', cb);
  };
}

/** Editor font size shared by every code editor and persisted per browser. */
export function useEditorFontSize() {
  const size = useSyncExternalStore(subscribe, read, () => FONT_DEFAULT);
  const setSize = useCallback((next: number | ((prev: number) => number)) => {
    const value = clamp(typeof next === 'function' ? next(read()) : next);
    try {
      localStorage.setItem(KEY, String(value));
    } catch {
      /* ignore */
    }
    window.dispatchEvent(new Event(EVENT));
  }, []);
  return [size, setSize] as const;
}
