import { useRef } from 'react';
import { CodeMirrorEditor, EditorToolbarControls, useFormatter } from './CodeMirrorEditor';
import { langFromFilename } from '../lib/format';
import { useToast } from './Toasts';

export interface CodeEditorProps {
  id?: string;
  value: string;
  onChange: (next: string) => void;
  filename: string;
  visibility: 'public' | 'private';
  visibilityLabel: string;
  placeholder?: string;
  height?: number;
  onInsertTemplate?: () => void;
  insertLabel?: string;
}

export function CodeEditor({
  id,
  value,
  onChange,
  filename,
  visibility,
  visibilityLabel,
  placeholder,
  height = 260,
  onInsertTemplate,
  insertLabel = 'Insert example',
}: CodeEditorProps) {
  const { push } = useToast();
  const lines = Math.max(1, value.split('\n').length);
  const lang = langFromFilename(filename);
  const valueRef = useRef(value);
  valueRef.current = value;
  const { formatting, format } = useFormatter(
    () => valueRef.current,
    onChange,
    lang,
    (msg) => push(msg, 'err'),
  );

  return (
    <div className="codeeditor">
      <div className="codetools">
        <span className="fname">{filename}</span>
        <span className={visibility === 'public' ? 'pill vis-pub' : 'pill vis-priv'}>
          <span className="dot" />
          {visibilityLabel}
        </span>
        <span className="spacer" />
        <span className="mono dim small">
          {value.length} chars · {lines} {lines === 1 ? 'line' : 'lines'}
        </span>
        <EditorToolbarControls onFormat={format} formatting={formatting} />
        {onInsertTemplate && (
          <button type="button" className="btn btn-sec btn-sm" onClick={onInsertTemplate}>
            {insertLabel}
          </button>
        )}
        <button
          type="button"
          className="btn btn-ghost btn-sm"
          disabled={value.length === 0}
          onClick={() => onChange('')}
        >
          Clear
        </button>
      </div>
      <div className="codebox" style={{ height: `${height}px` }}>
        <CodeMirrorEditor
          id={id}
          value={value}
          onChange={onChange}
          lang={lang}
          placeholder={placeholder}
          onFormatShortcut={format}
        />
      </div>
    </div>
  );
}
