import { useMemo, useState } from 'react';
import CodeMirror, { EditorView, keymap, Prec, type Extension } from '@uiw/react-codemirror';
import { java } from '@codemirror/lang-java';
import { python } from '@codemirror/lang-python';
import { HighlightStyle, indentUnit, syntaxHighlighting } from '@codemirror/language';
import { tags as t } from '@lezer/highlight';
import { formatCode, type EditorLang } from '../lib/format';
import { FONT_DEFAULT, FONT_MAX, FONT_MIN, useEditorFontSize } from '../state/editorPrefs';

// Colours come from CSS variables so the editor follows the light/dark theme automatically.
const lamplightTheme = EditorView.theme({
  '&': { height: '100%', backgroundColor: 'var(--code-bg)', color: 'var(--code-ink)' },
  '&.cm-focused': { outline: 'none' },
  '.cm-scroller': { fontFamily: 'var(--mono)', lineHeight: '1.6' },
  '.cm-content': { padding: '10px 0', caretColor: 'var(--amber)' },
  '.cm-line': { padding: '0 14px 0 8px' },
  '.cm-gutters': {
    backgroundColor: 'var(--code-gut-bg)',
    color: 'var(--code-gut)',
    borderRight: '1px solid var(--line-soft)',
  },
  '.cm-lineNumbers .cm-gutterElement': { padding: '0 8px 0 12px', minWidth: '32px' },
  '.cm-activeLine': { backgroundColor: 'color-mix(in srgb, var(--amber) 6%, transparent)' },
  '.cm-activeLineGutter': { backgroundColor: 'transparent', color: 'var(--amber)' },
  '.cm-cursor, .cm-dropCursor': { borderLeftColor: 'var(--amber)', borderLeftWidth: '2px' },
  '&.cm-focused > .cm-scroller > .cm-selectionLayer .cm-selectionBackground, .cm-selectionBackground, ::selection':
    { backgroundColor: 'color-mix(in srgb, var(--amber) 24%, transparent) !important' },
  '.cm-matchingBracket, &.cm-focused .cm-matchingBracket': {
    backgroundColor: 'color-mix(in srgb, var(--amber) 22%, transparent)',
    outline: '1px solid color-mix(in srgb, var(--amber) 55%, transparent)',
  },
  '.cm-selectionMatch': { backgroundColor: 'color-mix(in srgb, var(--violet-hi, #B79BC6) 18%, transparent)' },
  '.cm-foldPlaceholder': { backgroundColor: 'var(--panel-3)', border: 'none', color: 'var(--mut)' },
  '.cm-placeholder': { color: 'var(--dim)' },
  '.cm-panels': { backgroundColor: 'var(--bg-deep)', color: 'var(--ink)' },
  '.cm-panels-bottom': { borderTop: '1px solid var(--line-soft)' },
  '.cm-searchMatch': { backgroundColor: 'color-mix(in srgb, var(--amber) 30%, transparent)' },
  '.cm-tooltip': { backgroundColor: 'var(--panel-2)', border: '1px solid var(--line)', color: 'var(--ink)' },
  '.cm-tooltip-autocomplete > ul > li[aria-selected]': {
    backgroundColor: 'color-mix(in srgb, var(--amber) 22%, transparent)',
    color: 'var(--ink)',
  },
});

const lamplightHighlight = HighlightStyle.define([
  { tag: [t.keyword, t.modifier, t.controlKeyword, t.operatorKeyword, t.definitionKeyword], color: 'var(--syn-kw)' },
  { tag: [t.string, t.special(t.string), t.character], color: 'var(--syn-str)' },
  { tag: [t.comment, t.lineComment, t.blockComment, t.docComment], color: 'var(--syn-cm)', fontStyle: 'italic' },
  { tag: [t.number, t.bool, t.null, t.atom], color: 'var(--syn-num)' },
  { tag: [t.typeName, t.className, t.namespace], color: 'var(--syn-type)' },
  { tag: [t.function(t.variableName), t.function(t.propertyName), t.definition(t.function(t.variableName))], color: 'var(--syn-fn)' },
  { tag: [t.annotation, t.meta], color: 'var(--syn-meta)' },
  { tag: t.invalid, color: 'var(--rte)' },
]);

const baseExtensions: Extension[] = [
  lamplightTheme,
  syntaxHighlighting(lamplightHighlight),
  indentUnit.of('    '),
  EditorView.contentAttributes.of({ spellcheck: 'false', autocorrect: 'off', autocapitalize: 'off' }),
];

export interface CodeMirrorEditorProps {
  value: string;
  onChange: (next: string) => void;
  lang: EditorLang;
  placeholder?: string;
  /** CSS height, e.g. "100%" or "260px". */
  height?: string;
  /** Ctrl/Cmd+Enter handler (e.g. submit). */
  onModEnter?: () => void;
  /** Called by Shift+Alt+F. */
  onFormatShortcut?: () => void;
  id?: string;
}

export function CodeMirrorEditor({
  value,
  onChange,
  lang,
  placeholder,
  height = '100%',
  onModEnter,
  onFormatShortcut,
  id,
}: CodeMirrorEditorProps) {
  const [fontSize, setFontSize] = useEditorFontSize();

  const extensions = useMemo<Extension[]>(
    () => [
      ...baseExtensions,
      lang === 'python' ? python() : java(),
      Prec.highest(
        keymap.of([
          {
            key: 'Mod-Enter',
            run: () => {
              if (!onModEnter) return false;
              onModEnter();
              return true;
            },
          },
          {
            key: 'Shift-Alt-f',
            run: () => {
              if (!onFormatShortcut) return false;
              onFormatShortcut();
              return true;
            },
          },
          { key: 'Mod-=', run: () => (setFontSize((s) => s + 1), true) },
          { key: 'Mod--', run: () => (setFontSize((s) => s - 1), true) },
          { key: 'Mod-0', run: () => (setFontSize(FONT_DEFAULT), true) },
        ]),
      ),
    ],
    [lang, onModEnter, onFormatShortcut, setFontSize],
  );

  return (
    <div className="cm-host" style={{ height, fontSize: `${fontSize}px` }}>
      <CodeMirror
        id={id}
        value={value}
        onChange={onChange}
        height="100%"
        theme="none"
        placeholder={placeholder}
        extensions={extensions}
        indentWithTab
        basicSetup={{
          highlightActiveLine: true,
          highlightActiveLineGutter: true,
          foldGutter: true,
          bracketMatching: true,
          closeBrackets: true,
          autocompletion: true,
          highlightSelectionMatches: true,
          tabSize: 4,
        }}
      />
    </div>
  );
}

/** Toolbar controls: font size (A− 13 A+) and a Format button. */
export function EditorToolbarControls({
  onFormat,
  formatting,
}: {
  onFormat?: () => void;
  formatting?: boolean;
}) {
  const [fontSize, setFontSize] = useEditorFontSize();
  return (
    <>
      <div className="fontctl" role="group" aria-label="Editor font size">
        <button
          type="button"
          title="Smaller text (Ctrl −)"
          disabled={fontSize <= FONT_MIN}
          onClick={() => setFontSize((s) => s - 1)}
        >
          A−
        </button>
        <button
          type="button"
          className="fs"
          title="Reset text size (Ctrl 0)"
          onClick={() => setFontSize(FONT_DEFAULT)}
        >
          {fontSize}
        </button>
        <button
          type="button"
          title="Larger text (Ctrl =)"
          disabled={fontSize >= FONT_MAX}
          onClick={() => setFontSize((s) => s + 1)}
        >
          A+
        </button>
      </div>
      {onFormat && (
        <button
          type="button"
          className="btn btn-ghost btn-sm fmtbtn"
          title="Format code (Shift+Alt+F)"
          disabled={formatting}
          onClick={onFormat}
        >
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round">
            <path d="M4 6h16M4 12h10M4 18h13" />
          </svg>
          {formatting ? 'Formatting…' : 'Format'}
        </button>
      )}
    </>
  );
}

/** Hook wrapping formatCode with loading state + error reporting. */
export function useFormatter(
  getCode: () => string,
  setCode: (next: string) => void,
  lang: EditorLang,
  onError?: (msg: string) => void,
  onDone?: (changed: boolean) => void,
) {
  const [formatting, setFormatting] = useState(false);
  async function run() {
    if (formatting) return;
    const src = getCode();
    if (!src.trim()) return;
    setFormatting(true);
    try {
      const out = await formatCode(src, lang);
      if (out !== src) setCode(out);
      onDone?.(out !== src);
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      onError?.(`Could not format: ${msg.split('\n')[0]}`);
    } finally {
      setFormatting(false);
    }
  }
  return { formatting, format: run };
}
