import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AsgPill,
  bannerFor,
  Check,
  ChevronDown,
  ChevronRight,
  Clock,
  comparisonModeMeta,
  Countdown,
  Empty,
  Eye,
  Focus,
  fmtAgo,
  fmtLong,
  isTerminal,
  Reset as ResetIcon,
  Send,
  SubPill,
  TestPill,
  subStatusLabel,
  Terminal,
} from '../components/SharedUI';
import { useToast } from '../components/Toasts';
import { CodeMirrorEditor, EditorToolbarControls, useFormatter } from '../components/CodeMirrorEditor';
import { useSetCrumb } from '../state/crumb';
import { useHashQuery } from '../router';
import { data } from '../data';
import {
  getWsState,
  subscribeSubmissionStatus,
  subscribeWsState,
  type SubmissionStatusEvent,
  type WsConnectionState,
} from '../ws';
import type {
  AssignmentDetail,
  ProgrammingLanguage,
  SampleTestCase,
  SubmissionDetail,
  SubmissionStatus,
  SubmissionSummary,
} from '../types';

interface WsEventLogItem {
  id: number;
  time: string;
  topic: string;
  status: SubmissionStatus;
  grade: number | null;
}

function fmtWsTime(date = new Date()): string {
  const pad = (n: number, len = 2) => String(n).padStart(len, '0');
  return `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}.${pad(date.getMilliseconds(), 3)}`;
}

const TEMPLATES: Record<string, string> = {
  JAVA: `import java.io.*;

public class Main {
  public static void main(String[] args) throws Exception {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    String line;
    while ((line = br.readLine()) != null) {
      System.out.println(line);
    }
  }
}
`,
  PYTHON: `import sys


def main():
    for line in sys.stdin:
        print(line, end="")


if __name__ == "__main__":
    main()
`,
};

const templateFor = (lang: ProgrammingLanguage) => TEMPLATES[lang.toUpperCase()] ?? TEMPLATES.JAVA;
const starterFor = (lang: ProgrammingLanguage, asg?: AssignmentDetail | null) =>
  asg?.starterCode && asg.starterCode.trim().length > 0 ? asg.starterCode : templateFor(lang);
const filenameFor = (lang: ProgrammingLanguage) => (lang.toUpperCase() === 'PYTHON' ? 'main.py' : 'Main.java');
const langLabel = (lang: ProgrammingLanguage) => (lang.toUpperCase() === 'PYTHON' ? 'Python' : 'Java');
const draftKey = (assignmentId: number, lang: ProgrammingLanguage) => `lamplight-draft-${assignmentId}-${lang.toUpperCase()}`;

function readDraft(assignmentId: number, lang: ProgrammingLanguage): string | null {
  try {
    const specific = localStorage.getItem(draftKey(assignmentId, lang));
    if (specific !== null) return specific;
    if (lang.toUpperCase() === 'JAVA') {
      return localStorage.getItem(`lamplight-draft-${assignmentId}`);
    }
    return null;
  } catch {
    return null;
  }
}

export function WorkspaceView({ assignmentId }: { assignmentId: number }) {
  const { push } = useToast();
  const query = useHashQuery();
  const requestedSubParam = query.get('submission');
  const requestedSubId = requestedSubParam ? Number(requestedSubParam) : null;
  const [assignment, setAssignment] = useState<AssignmentDetail | null>(null);
  const [courseCode, setCourseCode] = useState('');
  const [submissions, setSubmissions] = useState<SubmissionSummary[]>([]);
  const [detail, setDetail] = useState<SubmissionDetail | null>(null);
  const [activeId, setActiveId] = useState<number | null>(null);
  const [language, setLanguage] = useState<ProgrammingLanguage>('JAVA');
  const [code, setCode] = useState(TEMPLATES.JAVA);
  const parseTab = (value: string | null): 'desc' | 'tests' | 'driver' | 'subs' =>
    value === 'tests' || value === 'driver' || value === 'subs' ? value : 'desc';
  const [tab, setTab] = useState<'desc' | 'tests' | 'driver' | 'subs'>(() => parseTab(query.get('tab')));
  const selectTab = (next: 'desc' | 'tests' | 'driver' | 'subs') => {
    setTab(next);
    const [base, qs = ''] = window.location.hash.split('?');
    const params = new URLSearchParams(qs);
    if (next === 'desc') {
      params.delete('tab');
    } else {
      params.set('tab', next);
    }
    const nextHash = params.toString() ? `${base}?${params.toString()}` : base;
    window.history.replaceState(null, '', nextHash);
  };
  useEffect(() => {
    setTab(parseTab(query.get('tab')));
  }, [query]);
  const [dockOpen, setDockOpen] = useState(false);
  const [dockTab, setDockTab] = useState<'result' | 'code'>('result');
  const [openSampleTests, setOpenSampleTests] = useState<number[]>([]);
  const [openResultTests, setOpenResultTests] = useState<number[]>([]);
  const toggleSampleTest = (id: number) =>
    setOpenSampleTests((cur) => (cur.includes(id) ? cur.filter((x) => x !== id) : [...cur, id]));
  const toggleResultTest = (id: number) =>
    setOpenResultTests((cur) => (cur.includes(id) ? cur.filter((x) => x !== id) : [...cur, id]));
  const [submitting, setSubmitting] = useState(false);
  const [loading, setLoading] = useState(true);
  const [focusMode, setFocusMode] = useState(false);
  const [leftWidth, setLeftWidth] = useState(46);
  const [wsView, setWsView] = useState<'problem' | 'editor' | 'result'>('editor');
  const [saveLabel, setSaveLabel] = useState('template loaded');
  const [wsState, setWsState] = useState<WsConnectionState>(() => getWsState());
  const [wsEvents, setWsEvents] = useState<WsEventLogItem[]>([]);

  const pollRef = useRef<number | null>(null);
  const wsSubRef = useRef<(() => void) | null>(null);
  const wsEventSeqRef = useRef(0);
  const aliveRef = useRef(true);
  const activeIdRef = useRef<number | null>(null);
  const splitRef = useRef<HTMLDivElement | null>(null);
  const codeRef = useRef(code);
  codeRef.current = code;
  const submitRef = useRef<() => void>(() => {});
  const { formatting, format: handleFormat } = useFormatter(
    () => codeRef.current,
    setCode,
    language.toUpperCase() === 'PYTHON' ? 'python' : 'java',
    (msg) => push(msg, 'err'),
  );
  const handleModEnter = useMemo(() => () => submitRef.current(), []);

  useSetCrumb([courseCode || 'Workspace'], assignment ? `${assignment.code} · ${assignment.title}` : 'Workspace');

  useEffect(() => {
    if (data.demo) return;
    return subscribeWsState(setWsState);
  }, []);

  const stopPolling = () => {
    if (pollRef.current !== null) {
      window.clearInterval(pollRef.current);
      pollRef.current = null;
    }
  };

  const stopWsSub = () => {
    if (wsSubRef.current !== null) {
      wsSubRef.current();
      wsSubRef.current = null;
    }
  };

  const fetchSubmissionDetail = async (submissionId: number) => {
    try {
      const next = await data.submission(submissionId);
      if (!aliveRef.current || activeIdRef.current !== submissionId) return;
      setDetail(next);
      setSubmissions((prev) =>
        prev.map((s) => (s.submissionId === submissionId ? { ...s, status: next.status, grade: next.grade } : s)),
      );
      if (isTerminal(next.status)) {
        stopPolling();
        stopWsSub();
      }
    } catch {
      if (activeIdRef.current === submissionId) stopPolling();
    }
  };

  const watchSubmission = (submissionId: number) => {
    stopPolling();
    stopWsSub();
    activeIdRef.current = submissionId;
    setWsEvents([]);

    // 1. Initial single fetch for current status + test details.
    fetchSubmissionDetail(submissionId);

    // 2. Subscribe to real-time STOMP push updates for this submission.
    if (!data.demo) {
      wsSubRef.current = subscribeSubmissionStatus(submissionId, (ev: SubmissionStatusEvent) => {
        if (!aliveRef.current || activeIdRef.current !== submissionId) return;
        const nextStatus = ev.submissionStatus;
        setWsEvents((prev) => [
          ...prev.slice(-7),
          {
            id: ++wsEventSeqRef.current,
            time: fmtWsTime(),
            topic: `/topic/submissions/${submissionId}`,
            status: nextStatus,
            grade: ev.grade,
          },
        ]);
        setSubmissions((prev) =>
          prev.map((s) =>
            s.submissionId === submissionId
              ? { ...s, status: nextStatus, grade: ev.grade ?? s.grade }
              : s,
          ),
        );
        setDetail((prev) =>
          prev && prev.submissionId === submissionId
            ? { ...prev, status: nextStatus, grade: ev.grade ?? prev.grade }
            : prev,
        );
        if (isTerminal(nextStatus)) {
          stopPolling();
          stopWsSub();
          // One final fetch to load public test-case breakdown.
          fetchSubmissionDetail(submissionId);
        }
      });
    }

    // 3. Fallback polling only when WS is not connected (or in demo mode).
    pollRef.current = window.setInterval(() => {
      if (data.demo || getWsState() !== 'connected') {
        fetchSubmissionDetail(submissionId);
      }
    }, 1800);
  };

  useEffect(() => {
    aliveRef.current = true;
    setLoading(true);
    (async () => {
      try {
        const loaded = await data.assignment(assignmentId);
        const rawSubs = await data.submissions(assignmentId);
        const subs = [...rawSubs].sort(
          (a, b) => a.attemptNumber - b.attemptNumber || a.submissionId - b.submissionId,
        );
        if (!aliveRef.current) return;
        setAssignment(loaded);
        setSubmissions(subs);
        data
          .course(loaded.courseId)
          .then((c) => aliveRef.current && setCourseCode(c.code))
          .catch(() => {});

        const allowed = loaded.allowedLanguages && loaded.allowedLanguages.length > 0 ? loaded.allowedLanguages : ['JAVA'];
        const latest = subs.length > 0 ? subs[subs.length - 1] : null;
        const target =
          (requestedSubId && Number.isFinite(requestedSubId)
            ? subs.find((s) => s.submissionId === requestedSubId)
            : null) ?? latest;
        const initialLang =
          target?.programmingLanguage && allowed.includes(target.programmingLanguage)
            ? target.programmingLanguage
            : allowed[0];
        setLanguage(initialLang);

        const draft = readDraft(assignmentId, initialLang);
        const targetMatchingCode =
          target && (!target.programmingLanguage || target.programmingLanguage === initialLang)
            ? target.sourceCode
            : undefined;
        setCode(draft ?? targetMatchingCode ?? starterFor(initialLang, loaded));
        setSaveLabel(
          draft !== null
            ? 'draft loaded'
            : targetMatchingCode !== undefined
              ? 'submission loaded'
              : loaded.starterCode?.trim()
                ? 'starter code loaded'
                : 'template loaded',
        );
        if (target) {
          setActiveId(target.submissionId);
          setDetail(null);
          setDockOpen(true);
          setDockTab('result');
          watchSubmission(target.submissionId);
        } else {
          activeIdRef.current = null;
          setActiveId(null);
          setDetail(null);
        }
      } catch (err: any) {
        push(err?.message || 'Could not open this assignment.', 'err');
      } finally {
        if (aliveRef.current) setLoading(false);
      }
    })();
    return () => {
      aliveRef.current = false;
      stopPolling();
      stopWsSub();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [assignmentId]);

  useEffect(() => {
    if (!requestedSubId || !Number.isFinite(requestedSubId) || submissions.length === 0) return;
    if (activeIdRef.current === requestedSubId) return;
    const match = submissions.find((s) => s.submissionId === requestedSubId);
    if (match) {
      openSubmission(match);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requestedSubId, submissions]);

  useEffect(() => {
    const id = window.setTimeout(() => {
      try {
        localStorage.setItem(draftKey(assignmentId, language), code);
        setSaveLabel('draft saved');
      } catch {}
    }, 700);
    return () => window.clearTimeout(id);
  }, [code, assignmentId, language]);

  const limit = assignment?.submissionLimit ?? 3;
  const attemptsLeft = Math.max(0, limit - submissions.length);
  const allowedLanguages: ProgrammingLanguage[] =
    assignment?.allowedLanguages && assignment.allowedLanguages.length > 0 ? assignment.allowedLanguages : ['JAVA'];
  const lines = code.split('\n').length;
  const activeSummary = submissions.find((s) => s.submissionId === activeId) ?? null;
  const activeStatus = detail?.status ?? activeSummary?.status ?? null;
  const results = detail?.sampleTestResults ?? [];
  const sampleTests = useMemo<SampleTestCase[]>(() => assignment?.sampleTestCases ?? [], [assignment]);

  function handleLanguageChange(nextLang: ProgrammingLanguage) {
    if (nextLang === language) return;
    try {
      localStorage.setItem(draftKey(assignmentId, language), code);
    } catch {}
    const draft = readDraft(assignmentId, nextLang);
    const matchingSub = [...submissions]
      .reverse()
      .find((s) => s.programmingLanguage?.toUpperCase() === nextLang.toUpperCase());
    setLanguage(nextLang);
    setCode(draft ?? matchingSub?.sourceCode ?? starterFor(nextLang, assignment));
    setSaveLabel(
      draft !== null
        ? 'draft loaded'
        : matchingSub
          ? 'submission loaded'
          : assignment?.starterCode?.trim()
            ? 'starter code loaded'
            : 'template loaded',
    );
  }

  async function handleSubmit() {
    if (!assignment || submitting) return;
    setSubmitting(true);
    try {
      const created = await data.createSubmission(assignment.id, code, language);
      setSubmissions((prev) => [...prev, created]);
      setActiveId(created.submissionId);
      setDetail({ ...created, passedTests: 0, totalTests: 0, sampleTestResults: [] });
      setDockOpen(true);
      setDockTab('result');
      setWsView('result');
      watchSubmission(created.submissionId);
      push(`Attempt #${created.attemptNumber} submitted (${langLabel(language)}) — judging started.`, 'ok');
    } catch (err: any) {
      push(err?.message || 'Submission failed.', 'err');
    } finally {
      setSubmitting(false);
    }
  }

  function handleReset() {
    setCode(starterFor(language, assignment));
    setSaveLabel(assignment?.starterCode?.trim() ? 'starter code loaded' : 'template loaded');
  }

  function handleCopy() {
    navigator.clipboard?.writeText(code).then(
      () => push('Code copied to clipboard.', 'ok'),
      () => push('Could not copy code.', 'err'),
    );
  }

  submitRef.current = handleSubmit;

  function startDrag(e: React.MouseEvent) {
    e.preventDefault();
    const container = splitRef.current;
    if (!container) return;
    const rect = container.getBoundingClientRect();
    const move = (ev: MouseEvent) => {
      const raw = ((ev.clientX - rect.left) / rect.width) * 100;
      setLeftWidth(Math.min(70, Math.max(28, raw)));
    };
    const up = () => {
      document.removeEventListener('mousemove', move);
      document.removeEventListener('mouseup', up);
    };
    document.addEventListener('mousemove', move);
    document.addEventListener('mouseup', up);
  }

  function openSubmission(s: SubmissionSummary) {
    setActiveId(s.submissionId);
    setDetail(null);
    setOpenResultTests([]);
    setDockOpen(true);
    setDockTab('result');
    setWsView('result');
    watchSubmission(s.submissionId);
  }

  if (loading) {
    return (
      <section className="screen on" id="scr-workspace">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Opening workspace…
        </div>
      </section>
    );
  }

  if (!assignment) {
    return (
      <section className="screen on" id="scr-workspace">
        <div className="card pad">
          <p>Assignment not found, or it is not published yet.</p>
        </div>
      </section>
    );
  }

  const banner = activeStatus ? bannerFor(activeStatus, assignment) : null;

  return (
    <section className="screen on" id="scr-workspace" data-wsview={wsView}>
      <div className="ws-head">
        <span className="ws-title">
          {assignment.code} · {assignment.title}
        </span>
        <span className="ws-chips" id="ws-chips">
          <AsgPill status={assignment.assignmentStatus} />
          <span className="langchip">{allowedLanguages.map(langLabel).join(' · ')}</span>
          <span className="pill st-queued">
            <span className="dot" />
            {submissions.length}/{limit} attempts
          </span>
          <span className="pill st-err">
            <Countdown until={assignment.closingTime} />
          </span>
        </span>
        <span className="ws-actions">
          <div className="ws-seg">
            {(['problem', 'editor', 'result'] as const).map((v) => (
              <button key={v} className={wsView === v ? 'on' : undefined} onClick={() => setWsView(v)}>
                {v === 'problem' ? 'Problem' : v === 'editor' ? 'Editor' : 'Result'}
              </button>
            ))}
          </div>
          <button className="iconbtn" title="Focus mode (hide problem panel)" onClick={() => setFocusMode((v) => !v)}>
            <Focus />
          </button>
          <button className="btn btn-sec btn-sm" title="Reset editor to template" onClick={handleReset}>
            <ResetIcon /> Reset
          </button>
          <button
            className="btn btn-primary"
            id="ws-submit"
            title="Submit your solution (⌘/Ctrl+Enter)"
            onClick={handleSubmit}
            disabled={submitting || attemptsLeft === 0 || assignment.assignmentStatus !== 'PUBLISHED'}
          >
            {submitting ? <span className="spin" /> : <Send />}
            {submitting ? 'Submitting…' : 'Submit'}
            <span className="mono" style={{ opacity: 0.7 }}>
              ⌘↵
            </span>
          </button>
        </span>
      </div>

      <div className="ws-split" id="ws-split" ref={splitRef}>
        <div className="ws-left" id="ws-left" style={{ width: `${leftWidth}%`, display: focusMode ? 'none' : undefined }}>
          <div className="ws-lefttabs" id="ws-lefttabs">
            <button className={tab === 'desc' ? 'tab on' : 'tab'} onClick={() => selectTab('desc')}>
              Description
            </button>
            <button className={tab === 'tests' ? 'tab on' : 'tab'} onClick={() => selectTab('tests')}>
              Tests<span className="cnt">{sampleTests.length}</span>
            </button>
            {assignment.driverCode && assignment.driverCode.trim().length > 0 && (
              <button className={tab === 'driver' ? 'tab on' : 'tab'} onClick={() => selectTab('driver')}>
                Driver
              </button>
            )}
            <button className={tab === 'subs' ? 'tab on' : 'tab'} onClick={() => selectTab('subs')}>
              Submissions<span className="cnt">{submissions.length}</span>
            </button>
          </div>

          <div className="ws-leftbody" id="ws-leftbody">
            {tab === 'desc' && (
              <>
                {(assignment.description || 'No description provided.')
                  .split(/\n{2,}/)
                  .filter(Boolean)
                  .map((para, i) => (
                    <p key={i} className="mut" style={{ marginBottom: '10px', whiteSpace: 'pre-line' }}>
                      {para}
                    </p>
                  ))}

                {sampleTests[0] && (
                  <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px', margin: '14px 0' }}>
                    <div>
                      <div className="iolabel">Sample input</div>
                      <div className="io">{sampleTests[0].input || '(no input)'}</div>
                    </div>
                    <div>
                      <div className="iolabel">Sample output</div>
                      <div className="io">{sampleTests[0].expectedOutput}</div>
                    </div>
                  </div>
                )}

                <div className="card pad" style={{ boxShadow: 'none' }}>
                  <div className="ws-ruled">
                    <span className="k">Opens</span>
                    <span className="v">{fmtLong(assignment.openingTime)}</span>
                  </div>
                  <div className="ws-ruled">
                    <span className="k">Closes</span>
                    <span className="v">{fmtLong(assignment.closingTime)}</span>
                  </div>
                  <div className="ws-ruled">
                    <span className="k">Attempt limit</span>
                    <span className="v">
                      {limit} · best counts ({attemptsLeft} left)
                    </span>
                  </div>
                  <div className="ws-ruled" title={comparisonModeMeta(assignment.comparisonMode).description}>
                    <span className="k">Comparison</span>
                    <span className="v">{comparisonModeMeta(assignment.comparisonMode).label}</span>
                  </div>
                  {assignment.timeLimitMs && (
                    <div className="ws-ruled">
                      <span className="k">Limits</span>
                      <span className="v">
                        {(assignment.timeLimitMs / 1000).toFixed(1)}s ·{' '}
                        {Math.round((assignment.memoryLimitKib ?? 0) / 1024)}MB / test
                      </span>
                    </div>
                  )}
                </div>

                <div className="notice violet" style={{ marginTop: '12px' }}>
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                    <path d="M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6Z" />
                    <circle cx="12" cy="12" r="2.6" />
                  </svg>
                  <div>
                    <b>Visibility.</b> Public tests show exact input/output. Hidden tests are graded silently — name and
                    verdict only.
                  </div>
                </div>
              </>
            )}

            {tab === 'tests' && (
              <div>
                {sampleTests.length === 0 ? (
                  <Empty icon={<Terminal />} padding={26}>
                    Public tests are not available for this assignment.
                  </Empty>
                ) : (
                  sampleTests.map((t, i) => {
                    const isOpen = openSampleTests.includes(t.id);
                    return (
                    <div key={t.id} style={{ borderBottom: '1px solid var(--line-soft)' }}>
                      <button className="ws-testrow" onClick={() => toggleSampleTest(t.id)}>
                        {isOpen ? (
                          <ChevronDown className="expandchev" />
                        ) : (
                          <ChevronRight className="expandchev" />
                        )}
                        <span className="idx">{i + 1}</span>
                        <span className="nm">{t.name || `Sample test ${i + 1}`}</span>
                        <span className="tm">public</span>
                      </button>
                      {isOpen && (
                        <div style={{ padding: '0 8px 14px 40px' }}>
                          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px' }}>
                            <div>
                              <div className="iolabel">Input</div>
                              <div className="io">{t.input || '(no input)'}</div>
                            </div>
                            <div>
                              <div className="iolabel">Expected</div>
                              <div className="io">{t.expectedOutput}</div>
                            </div>
                          </div>
                        </div>
                      )}
                    </div>
                    );
                  })
                )}
              </div>
            )}

            {tab === 'driver' && assignment.driverCode && (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                <div className="dim small">
                  Read-only test harness executed with your submission.
                </div>
                <div className="codebox" style={{ maxHeight: '60vh', overflow: 'auto' }}>
                  <div className="gutter">
                    {assignment.driverCode.split('\n').map((_, i) => (
                      <span key={i}>
                        {i + 1}
                        <br />
                      </span>
                    ))}
                  </div>
                  <pre>{assignment.driverCode}</pre>
                </div>
              </div>
            )}

            {tab === 'subs' && (
              <div>
                {submissions.length === 0 ? (
                  <Empty icon={<Terminal />} padding={26}>
                    No attempts yet — submit to see verdicts here.
                  </Empty>
                ) : (
                  [...submissions].reverse().map((s) => (
                    <button
                      key={s.submissionId}
                      className="ws-testrow"
                      onClick={() => openSubmission(s)}
                      style={{
                        borderBottom: '1px solid var(--line-soft)',
                        background:
                          activeId === s.submissionId
                            ? 'color-mix(in srgb, var(--amber) 10%, transparent)'
                            : undefined,
                      }}
                    >
                      <span className="idx">#{s.attemptNumber}</span>
                      <span className="nm">
                        <SubPill status={s.status} />
                      </span>
                      <span className="tm">{typeof s.grade === 'number' ? s.grade.toFixed(1) : subStatusLabel(s.status)}</span>
                    </button>
                  ))
                )}
              </div>
            )}

          </div>
        </div>

        {!focusMode && (
          <div
            className="ws-divider"
            id="ws-div"
            title="Drag to resize · double-click to reset"
            onMouseDown={startDrag}
            onDoubleClick={() => setLeftWidth(46)}
          />
        )}

        <div className="ws-right">
          <div className="ws-editor">
            <div className="codetools">
              <select
                className="ws-langselect"
                aria-label="Programming language"
                value={language}
                disabled={allowedLanguages.length <= 1}
                onChange={(e) => handleLanguageChange(e.target.value)}
              >
                {allowedLanguages.map((l) => (
                  <option key={l} value={l}>
                    {langLabel(l)}
                  </option>
                ))}
              </select>
              <span className="fname">{filenameFor(language)}</span>
              <span className="mono dim small" id="ws-save">
                {saveLabel}
              </span>
              <span className="spacer" />
              <span className="mono dim small" id="ws-count">
                {code.length} chars · {lines} lines
              </span>
              <EditorToolbarControls onFormat={handleFormat} formatting={formatting} />
              <button className="iconbtn" title="Copy code" onClick={handleCopy}>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                  <rect x="9" y="9" width="12" height="12" rx="2" />
                  <path d="M5 15V5a2 2 0 0 1 2-2h10" />
                </svg>
              </button>
            </div>
            <div className="codebox">
              <CodeMirrorEditor
                id="ws-area"
                value={code}
                onChange={setCode}
                lang={language.toUpperCase() === 'PYTHON' ? 'python' : 'java'}
                onModEnter={handleModEnter}
                onFormatShortcut={handleFormat}
              />
            </div>
          </div>

          <div className={dockOpen ? 'ws-dock' : 'ws-dock collapsed'} id="ws-dock">
            <div className="ws-dockhead" onClick={() => setDockOpen((v) => !v)}>
              <span
                id="ws-dockchev"
                className="expandchev"
                style={{ transform: dockOpen ? 'rotate(90deg)' : undefined }}
              >
                <ChevronRight />
              </span>
              <span className="dt">Console</span>
              {!data.demo && (
                <span
                  className={
                    wsState === 'connected'
                      ? 'pill st-ok'
                      : wsState === 'connecting'
                        ? 'pill st-run'
                        : 'pill st-queued'
                  }
                  style={{ marginLeft: '6px' }}
                  title="Real-time STOMP WebSocket connection status"
                >
                  <span className={wsState === 'connected' ? 'livedot' : 'dot'} />
                  {wsState === 'connected'
                    ? 'WS Live'
                    : wsState === 'connecting'
                      ? 'WS Connecting'
                      : 'Polling fallback'}
                </span>
              )}
              <span id="ws-docksum" className="dim small">
                {activeStatus ? (
                  <>
                    <SubPill status={activeStatus} />
                    {typeof (detail?.grade ?? activeSummary?.grade) === 'number' && (
                      <span className="mono" style={{ marginLeft: '6px' }}>
                        grade {(detail?.grade ?? activeSummary?.grade)?.toFixed(1)}
                      </span>
                    )}
                  </>
                ) : (
                  'no submission selected — submit to judge here'
                )}
              </span>
              <span className="spacer" />
              <span className="ws-docktabs" id="ws-docktabs" onClick={(e) => e.stopPropagation()}>
                <button className={dockTab === 'result' ? 'on' : undefined} onClick={() => setDockTab('result')}>
                  Result
                </button>
                <button className={dockTab === 'code' ? 'on' : undefined} onClick={() => setDockTab('code')}>
                  Code
                </button>
              </span>
              <button
                className="iconbtn"
                title="Collapse"
                onClick={(e) => {
                  e.stopPropagation();
                  setDockOpen(false);
                }}
              >
                <ChevronDown />
              </button>
            </div>

            <div className="ws-dockbody" id="ws-dockbody">
              {dockTab === 'code' ? (
                <pre className="mono" style={{ margin: 0, whiteSpace: 'pre-wrap', fontSize: '12.6px', lineHeight: 1.65 }}>
                  {detail?.sourceCode ?? activeSummary?.sourceCode ?? code}
                </pre>
              ) : !activeStatus || !banner ? (
                <Empty icon={<Terminal />} padding={26}>
                  Your judging console lives here. Submit and watch tests run live — no page jumps.
                </Empty>
              ) : (
                <>
                  <div className={`banner ${banner.cls}`}>
                    <div className="bic">
                      {banner.icon === 'check' ? <Check /> : banner.icon === 'eye' ? <Eye /> : <Clock />}
                    </div>
                    <div>
                      <h3>{banner.title}</h3>
                      <p>{banner.text}</p>
                    </div>
                    <span className="spacer" style={{ marginLeft: 'auto' }} />
                    <span className="mono small dim">
                      attempt #{activeSummary?.attemptNumber ?? '—'} · {fmtAgo(activeSummary?.submittedAt)}
                    </span>
                  </div>

                  <div className="timeline">
                    {[
                      {
                        label: 'Queued',
                        state: activeStatus === 'QUEUED' ? 'now' : 'done',
                      },
                      {
                        label: 'Running',
                        state:
                          activeStatus === 'RUNNING'
                            ? 'now'
                            : activeStatus === 'QUEUED'
                              ? 'pending'
                              : 'done',
                      },
                      {
                        label:
                          activeStatus === 'SYSTEM_ERROR'
                            ? 'Failed'
                            : activeStatus === 'NOT_RUN'
                              ? 'Not run'
                              : 'Completed',
                        state:
                          activeStatus === 'SYSTEM_ERROR'
                            ? 'fail'
                            : activeStatus === 'NOT_RUN' || !isTerminal(activeStatus)
                              ? 'pending'
                              : 'done',
                      },
                    ].map((step, i, all) => (
                      <React.Fragment key={step.label}>
                        <div className={`tstep ${step.state === 'pending' ? '' : step.state}`.trim()}>
                          <span className="tdot">
                            {step.state === 'done' ? <Check /> : step.state === 'fail' ? '!' : null}
                          </span>
                          <span className="tl">{step.label}</span>
                        </div>
                        {i < all.length - 1 && (
                          <div
                            className={
                              all[i + 1].state === 'done' || all[i + 1].state === 'fail' ? 'tline done' : 'tline'
                            }
                          />
                        )}
                      </React.Fragment>
                    ))}
                  </div>

                  <div className="small mut" style={{ margin: '8px 2px' }}>
                    Passed{' '}
                    <b style={{ color: 'var(--ink)' }}>
                      {detail ? `${detail.passedTests}/${detail.totalTests}` : '—'}
                    </b>{' '}
                    · grade{' '}
                    <span className="grademid mono">
                      {typeof (detail?.grade ?? activeSummary?.grade) === 'number'
                        ? (detail?.grade ?? activeSummary?.grade)?.toFixed(1)
                        : '—'}
                    </span>{' '}
                    · hidden tests counted silently
                    {wsEvents.length > 0 && (
                      <span className="mono" style={{ marginLeft: '8px', color: 'var(--ok)' }}>
                        · pushed via WebSocket ({wsEvents.length} event{wsEvents.length === 1 ? '' : 's'})
                      </span>
                    )}
                  </div>

                  {wsEvents.length > 0 && (
                    <div
                      className="io"
                      style={{
                        margin: '8px 0 12px',
                        padding: '8px 10px',
                        fontSize: '11.5px',
                        lineHeight: 1.55,
                      }}
                    >
                      <div className="iolabel" style={{ marginBottom: '4px' }}>
                        Live WebSocket push events
                      </div>
                      {wsEvents.map((ev) => (
                        <div key={ev.id} className="mono">
                          <span className="dim">{ev.time}</span>{' '}
                          <span style={{ color: 'var(--ok)' }}>[WS]</span>{' '}
                          <span className="mut">{ev.topic}</span> →{' '}
                          <b style={{ color: 'var(--ink)' }}>{ev.status}</b>
                          {typeof ev.grade === 'number' ? ` (grade ${ev.grade.toFixed(1)})` : ''}
                        </div>
                      ))}
                    </div>
                  )}

                  {detail?.errorString && (
                    <div style={{ margin: '8px 0 12px' }}>
                      <div className="iolabel" style={{ color: 'var(--ce)' }}>Compiler / run error</div>
                      <div className="io io-err">{detail.errorString}</div>
                    </div>
                  )}

                  {results.length === 0 ? (
                    <p className="dim small" style={{ padding: '8px 2px' }}>
                      {isTerminal(activeStatus)
                        ? 'No public test detail was returned for this attempt.'
                        : 'Waiting for the runner to report test results…'}
                    </p>
                  ) : (
                    results.map((r) => {
                      const isOpen = openResultTests.includes(r.testId);
                      return (
                      <div key={`${r.testId}-${r.displayOrder}`} style={{ borderBottom: '1px solid var(--line-soft)' }}>
                        <button
                          className="ws-testrow"
                          onClick={() => toggleResultTest(r.testId)}
                        >
                          {isOpen ? (
                            <ChevronDown className="expandchev" />
                          ) : (
                            <ChevronRight className="expandchev" />
                          )}
                          <span className="idx">{r.displayOrder}</span>
                          <span className="nm">{r.testName || `Test ${r.displayOrder}`}</span>
                          <span className="tm">
                            {r.executionTimeMs ?? '—'} ms · {Math.round((r.memoryUsedKib ?? 0) / 1024)} MB
                          </span>
                          <TestPill status={r.status} />
                        </button>
                        {isOpen && (
                          <div className="rowdetail" style={{ padding: '0 8px 14px 40px' }}>
                            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px' }}>
                              <div>
                                <div className="iolabel">Input</div>
                                <div className="io">{r.input || '(no input)'}</div>
                              </div>
                              <div>
                                <div className="iolabel">Expected</div>
                                <div className="io">{r.expectedOutput}</div>
                              </div>
                            </div>
                            <div style={{ marginTop: '10px' }}>
                              <div className="iolabel">Your output</div>
                              <div className="io">{r.actualOutput ?? '(none)'}</div>
                            </div>
                            {r.stderr && (
                              <div style={{ marginTop: '10px' }}>
                                <div className="iolabel" style={{ color: 'var(--rte)' }}>Stderr</div>
                                <div className="io io-err">{r.stderr}</div>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                      );
                    })
                  )}
                </>
              )}

            </div>
          </div>
        </div>

      </div>

    </section>
  );

}

