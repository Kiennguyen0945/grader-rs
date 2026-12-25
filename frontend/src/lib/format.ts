// Client-side code formatting via lazily-loaded WASM formatters.
// The formatter bundles (~1–3 MB) are only fetched the first time a user clicks "Format".

export type EditorLang = 'java' | 'python';

export const langFromFilename = (filename: string): EditorLang =>
  filename.toLowerCase().endsWith('.py') ? 'python' : 'java';

// Google-based Java style with 4-space indent (the convention most students learn).
const JAVA_STYLE = `{BasedOnStyle: Google, IndentWidth: 4, ContinuationIndentWidth: 8, ColumnLimit: 100, AllowShortFunctionsOnASingleLine: None, AllowShortIfStatementsOnASingleLine: Never, AllowShortLoopsOnASingleLine: false, AllowShortBlocksOnASingleLine: Never}`;

type ClangModule = typeof import('@wasm-fmt/clang-format/vite');
type RuffModule = typeof import('@wasm-fmt/ruff_fmt/vite');

let clangPromise: Promise<ClangModule> | null = null;
let ruffPromise: Promise<RuffModule> | null = null;

function loadClang(): Promise<ClangModule> {
  clangPromise ??= import('@wasm-fmt/clang-format/vite').then(async (m) => {
    await m.default();
    return m;
  });
  clangPromise.catch(() => (clangPromise = null));
  return clangPromise;
}

function loadRuff(): Promise<RuffModule> {
  ruffPromise ??= import('@wasm-fmt/ruff_fmt/vite').then(async (m) => {
    await m.default();
    return m;
  });
  ruffPromise.catch(() => (ruffPromise = null));
  return ruffPromise;
}

/** Formats source code. Throws with a readable message on syntax errors. */
export async function formatCode(source: string, lang: EditorLang): Promise<string> {
  if (lang === 'python') {
    const ruff = await loadRuff();
    return ruff.format(source, 'main.py', { indent_style: 'space', indent_width: 4, line_width: 100 });
  }
  const clang = await loadClang();
  const out = clang.format(source, 'Main.java', JAVA_STYLE);
  return out.endsWith('\n') ? out : `${out}\n`;
}
