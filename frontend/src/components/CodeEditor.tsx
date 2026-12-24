import React, { useRef } from 'react';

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
  const gutterRef = useRef<HTMLDivElement | null>(null);
  const lines = Math.max(1, value.split('\n').length);
  const indent = filename.endsWith('.py') ? '    ' : '  ';

  function handleKeyDown(e: React.KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === 'Tab') {
      e.preventDefault();
      const el = e.currentTarget;
      const start = el.selectionStart;
      const end = el.selectionEnd;
      const next = `${value.slice(0, start)}${indent}${value.slice(end)}`;
      onChange(next);
      requestAnimationFrame(() => {
        el.selectionStart = el.selectionEnd = start + indent.length;
      });
    }
  }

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
        <div className="gutter" ref={gutterRef}>
          {Array.from({ length: lines }, (_, i) => (
            <React.Fragment key={i}>
              {i + 1}
              <br />
            </React.Fragment>
          ))}
        </div>
        <textarea
          id={id}
          spellCheck={false}
          value={value}
          placeholder={placeholder}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={handleKeyDown}
          onScroll={(e) => {
            if (gutterRef.current) gutterRef.current.scrollTop = e.currentTarget.scrollTop;
          }}
        />
      </div>
    </div>
  );
}
