import { Fragment, useEffect, useMemo, useRef, useState } from 'react';
import {
  AsgPill,
  ChevronDown,
  ChevronRight,
  Clock,
  Empty,
  GradeCell,
  Lamp,
  Reset as ResetIcon,
  Send,
  SubPill,
  Terminal,
  TestPill,
  comparisonModeMeta,
  fmtAgo,
  isTerminal,
} from '../components/SharedUI';
import { CodeMirrorEditor, EditorToolbarControls, useFormatter } from '../components/CodeMirrorEditor';
import { useToast } from '../components/Toasts';
import { useSetCrumb } from '../state/crumb';
import { data } from '../data';
import { navigate } from '../router';
import { getWsState, subscribeSubmissionStatus, type SubmissionStatusEvent } from '../ws';
import type {
  AssignmentDetail,
  ProgrammingLanguage,
  SubmissionDetail,
  SubmissionSummary,
  TestCase,
} from '../types';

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
const langLabel = (lang: ProgrammingLanguage) => (lang.toUpperCase() === 'PYTHON' ? 'Python' : 'Java');
const draftKey = (assignmentId: number, lang: ProgrammingLanguage) =>
  `lamplight-testrun-${assignmentId}-${lang.toUpperCase()}`;

function readDraft(assignmentId: number, lang: ProgrammingLanguage): string | null {
  try {
    return localStorage.getItem(draftKey(assignmentId, lang));
  } catch {
    return null;
  }
}

export function TestRunPreviewView({ assignmentId }: { assignmentId: number }) {
  const { push } = useToast();
  const [assignment, setAssignment] = useState<AssignmentDetail | null>(null);
  const [tests, setTests] = useState<TestCase[]>([]);
  const [runs, setRuns] = useState<SubmissionSummary[]>([]);
  const [activeId, setActiveId] = useState<number | null>(null);
  const [detail, setDetail] = useState<SubmissionDetail | null>(null);
  const [expanded, setExpanded] = useState<number[]>([]);
  const [language, setLanguage] = useState<ProgrammingLanguage>('JAVA');
  const [code, setCode] = useState(TEMPLATES.JAVA);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');

  const aliveRef = useRef(true);
  const activeIdRef = useRef<number | null>(null);
  const pollRef = useRef<number | null>(null);
  const wsSubRef = useRef<(() => void) | null>(null);

  useSetCrumb(['Teaching'], assignment ? `${assignment.code} · Test preview` : 'Test preview');

  const stopPolling = () => {
    if (pollRef.current !== null) {
      window.clearInterval(pollRef.current);
      pollRef.current = null;
    }
  };

  const stopWsSub = () => {
    if (wsSubRef.current) {
      wsSubRef.current();
      wsSubRef.current = null;
    }
  };

  const fetchDetail = async (submissionId: number) => {
    try {
      const d = await data.submission(submissionId);
      if (!aliveRef.current || activeIdRef.current !== submissionId) return;
      setDetail(d);
      setRuns((prev) =>
        prev.map((r) =>
          r.submissionId === submissionId
            ? { ...r, status: d.status, grade: d.grade }
            : r,
        ),
      );
      if (isTerminal(d.status)) {
        stopPolling();
        stopWsSub();
      }
    } catch {
      // ignore transient polling errors
    }
  };

  const watchRun = (submissionId: number) => {
    stopPolling();
    stopWsSub();
    activeIdRef.current = submissionId;
    setActiveId(submissionId);
    fetchDetail(submissionId);

    if (!data.demo) {
      wsSubRef.current = subscribeSubmissionStatus(submissionId, (ev: SubmissionStatusEvent) => {
        if (!aliveRef.current || activeIdRef.current !== submissionId) return;
        const nextStatus = ev.submissionStatus;
        setRuns((prev) =>
          prev.map((r) =>
            r.submissionId === submissionId
              ? { ...r, status: nextStatus, grade: ev.grade ?? r.grade }
              : r,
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
          fetchDetail(submissionId);
        }
      });
    }

    pollRef.current = window.setInterval(() => {
      if (data.demo || getWsState() !== 'connected') {
        fetchDetail(submissionId);
      }
    }, 1800);
  };

  useEffect(() => {
    aliveRef.current = true;
    setLoading(true);
    setError('');
    (async () => {
      try {
        const [asg, testList, runList] = await Promise.all([
          data.assignment(assignmentId),
          data.tests(assignmentId).catch(() => [] as TestCase[]),
          data.testRuns(assignmentId).catch(() => [] as SubmissionSummary[]),
        ]);
        if (!aliveRef.current) return;
        setAssignment(asg);
        setTests(testList);
        setRuns(runList);

        const allowed =
          asg.allowedLanguages && asg.allowedLanguages.length > 0
            ? asg.allowedLanguages
            : ['JAVA'];
        const latest = runList[0] ?? null;
        const initLang =
          latest?.programmingLanguage && allowed.includes(latest.programmingLanguage)
            ? latest.programmingLanguage
            : allowed[0];
        setLanguage(initLang);

        const savedDraft = readDraft(assignmentId, initLang);
        const latestCode =
          latest && (!latest.programmingLanguage || latest.programmingLanguage === initLang)
            ? latest.sourceCode
            : undefined;
        setCode(savedDraft ?? latestCode ?? starterFor(initLang, asg));

        if (latest) {
          watchRun(latest.submissionId);
        } else {
          activeIdRef.current = null;
          setActiveId(null);
          setDetail(null);
        }
      } catch (err: any) {
        if (aliveRef.current) {
          setError(err?.message || 'Could not load assignment for test preview.');
        }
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
    const id = window.setTimeout(() => {
      try {
        localStorage.setItem(draftKey(assignmentId, language), code);
      } catch {}
    }, 350);
    return () => window.clearTimeout(id);
  }, [assignmentId, language, code]);

  const allowedLanguages = useMemo(
    () =>
      assignment?.allowedLanguages && assignment.allowedLanguages.length > 0
        ? assignment.allowedLanguages
        : (['JAVA'] as ProgrammingLanguage[]),
    [assignment],
  );

  const editorLang = language.toUpperCase() === 'PYTHON' ? 'python' : 'java';
  const { format, formatting } = useFormatter(
    () => code,
    setCode,
    editorLang,
    (msg) => push(msg, 'err'),
    (changed) => push(changed ? 'Formatted code.' : 'Already formatted.', 'ok'),
  );

  function switchLanguage(nextLang: ProgrammingLanguage) {
    if (nextLang === language) return;
    setLanguage(nextLang);
    const saved = readDraft(assignmentId, nextLang);
    setCode(saved ?? starterFor(nextLang, assignment));
  }

  function resetCode() {
    setCode(starterFor(language, assignment));
  }

  async function runPreview() {
    if (running) return;
    setError('');
    if (!code.trim()) {
      setError('Source code is required.');
      return;
    }
    if (tests.length === 0) {
      setError('Add at least one test case before running a test preview.');
      return;
    }
    setRunning(true);
    try {
      const created = await data.createTestRun(assignmentId, code, language);
      setRuns((prev) => [created, ...prev.filter((r) => r.submissionId !== created.submissionId)]);
      setDetail(null);
      setExpanded([]);
      watchRun(created.submissionId);
      push(`Test run #${created.attemptNumber} queued.`, 'ok');
    } catch (err: any) {
      const msg = err?.message || 'Could not start test run.';
      setError(msg);
      push(msg, 'err');
    } finally {
      setRunning(false);
    }
  }

  function selectRun(run: SubmissionSummary) {
    setExpanded([]);
    watchRun(run.submissionId);
  }

  function loadRunIntoEditor(run: SubmissionSummary) {
    if (run.programmingLanguage && allowedLanguages.includes(run.programmingLanguage)) {
      setLanguage(run.programmingLanguage);
    }
    setCode(run.sourceCode);
    push(`Loaded code from test run #${run.attemptNumber}.`, 'ok');
  }

  const testResults = detail ? (detail.testResults ?? detail.sampleTestResults ?? []) : [];
  const publicMap = useMemo(() => {
    const map = new Map<number, boolean>();
    for (const t of tests) map.set(t.testId, t.isPublic);
    return map;
  }, [tests]);
  const isActive = detail ? !isTerminal(detail.status) : activeId !== null;
  const cmpMeta = comparisonModeMeta(assignment?.comparisonMode);

  if (loading) {
    return (
      <section className="screen on" id="scr-test-runs">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Loading test preview…
        </div>
      </section>
    );
  }

  if (!assignment) {
    return (
      <section className="screen on" id="scr-test-runs">
        <div className="card pad">
          <p>{error || 'Assignment not found.'}</p>
          <button className="btn btn-sec btn-sm" style={{ marginTop: '12px' }} onClick={() => navigate('/teach')}>
            Back to dashboard
          </button>
        </div>
      </section>
    );
  }

  return (
    <section className="screen on" id="scr-test-runs">
      <span className="kicker">{assignment.code} · test run preview</span>
      <h1 className="pagetitle" style={{ margin: '6px 0 2px' }}>
        {assignment.title}
      </h1>

      <div className="toolbar" style={{ marginTop: '10px' }}>
        <button
          className="btn btn-ghost btn-sm"
          onClick={() => navigate(`/teach/courses/${assignment.courseId}`)}
        >
          ← Course
        </button>
        <button
          className="btn btn-ghost btn-sm"
          onClick={() => navigate(`/teach/assignments/${assignment.id}/edit`)}
        >
          Assignment settings
        </button>
        <button
          className="btn btn-ghost btn-sm"
          onClick={() => navigate(`/teach/assignments/${assignment.id}/tests`)}
        >
          Test cases ({tests.length})
        </button>
        <button
          className="btn btn-ghost btn-sm"
          onClick={() => navigate(`/teach/assignments/${assignment.id}/submissions`)}
        >
          Submissions
        </button>
        <span className="spacer" />
        <AsgPill status={assignment.assignmentStatus} />
        <span className="mono dim small" title={cmpMeta.description}>
          {cmpMeta.label}
        </span>
        <button
          className="btn btn-primary btn-sm"
          onClick={runPreview}
          disabled={running || tests.length === 0}
          title="Ctrl/Cmd + Enter"
        >
          <Send size={13} />
          {running ? 'Queueing…' : 'Run test preview'}
        </button>
      </div>

      {error && (
        <div className="notice red" style={{ marginBottom: '16px' }}>
          <Terminal />
          <span>{error}</span>
        </div>
      )}

      {tests.length === 0 && (
        <div className="notice amber" style={{ marginBottom: '16px' }}>
          <Terminal />
          <span>
            This assignment has no test cases yet. Add at least one test case before running a test preview.
          </span>
          <span className="spacer" />
          <button
            className="btn btn-sec btn-sm"
            onClick={() => navigate(`/teach/assignments/${assignment.id}/tests`)}
          >
            Add test cases
          </button>
        </div>
      )}

      <div className="grid2" style={{ alignItems: 'start' }}>
        {/* Left: Reference solution editor */}
        <div className="card">
          <div className="cardhead">
            <h2 className="cardtitle">Reference solution</h2>
            <span className="spacer" />
            {allowedLanguages.length > 1 ? (
              <select
                className="inp"
                style={{ width: 'auto', padding: '4px 10px', fontSize: '12px' }}
                value={language}
                onChange={(e) => switchLanguage(e.target.value as ProgrammingLanguage)}
              >
                {allowedLanguages.map((lang) => (
                  <option key={lang} value={lang}>
                    {langLabel(lang)}
                  </option>
                ))}
              </select>
            ) : (
              <span className="mono dim small">{langLabel(language)}</span>
            )}
            <EditorToolbarControls
              onFormat={format}
              formatting={formatting}
            />
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              title="Reset to starter code"
              onClick={resetCode}
            >
              <ResetIcon size={13} />
            </button>
          </div>

          <div
            className="codebox"
            style={{
              height: '64vh',
              minHeight: '460px',
              border: 'none',
              borderRadius: 0,
              borderBottom: '1px solid var(--line-soft)',
            }}
          >
            <CodeMirrorEditor
              value={code}
              onChange={setCode}
              lang={editorLang}
              height="100%"
              onModEnter={runPreview}
              onFormatShortcut={format}
            />
          </div>

          <div className="toolbar" style={{ padding: '12px 16px', margin: 0 }}>
            <span className="dim small">
              Dry-run against all {tests.length} test case{tests.length === 1 ? '' : 's'} · does not affect
              student counts or lock tests
            </span>
            <span className="spacer" />
            <button
              className="btn btn-primary btn-sm"
              onClick={runPreview}
              disabled={running || tests.length === 0}
            >
              <Send size={13} />
              {running ? 'Queueing…' : 'Run test preview'}
            </button>
          </div>
        </div>

        {/* Right: Active run results + history */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
          <div className="card">
            <div className="cardhead">
              <h2 className="cardtitle">
                {detail ? `Run #${detail.attemptNumber} results` : 'Test results'}
              </h2>
              <span className="spacer" />
              {detail && <SubPill status={detail.status} />}
              {detail && (
                <button
                  className="btn btn-ghost btn-sm"
                  onClick={() => navigate(`/teach/submissions/${detail.submissionId}`)}
                >
                  Full review
                </button>
              )}
            </div>

            {!detail && !isActive ? (
              <Empty icon={<Lamp size={22} />}>
                Run a reference solution on the left to verify your test cases before publishing.
              </Empty>
            ) : (
              <div style={{ padding: '14px 16px' }}>
                {isActive && (
                  <div className="notice violet" style={{ marginBottom: '12px' }}>
                    <Clock size={15} />
                    <span>Grading in progress… results update automatically.</span>
                  </div>
                )}

                {detail && (
                  <>
                    <div style={{ display: 'flex', alignItems: 'baseline', gap: '10px', marginBottom: '8px' }}>
                      <span className="dispnum" style={{ fontSize: '28px' }}>
                        <GradeCell grade={detail.grade} />
                      </span>
                      <span className="dim small">/ 10</span>
                      <span className="spacer" />
                      <span className="mono dim small">
                        {detail.passedTests}/{detail.totalTests} passed
                      </span>
                    </div>
                    <div className="judgebar" style={{ marginBottom: '14px' }}>
                      <div
                        className="fill"
                        style={{
                          width: `${
                            detail.totalTests === 0
                              ? 0
                              : Math.round((detail.passedTests / detail.totalTests) * 100)
                          }%`,
                        }}
                      />
                    </div>

                    {detail.errorString && (
                      <div style={{ marginBottom: '14px' }}>
                        <div className="iolabel" style={{ color: 'var(--ce)' }}>
                          Compiler / run error
                        </div>
                        <div className="io io-err">{detail.errorString}</div>
                      </div>
                    )}

                    {testResults.length > 0 && (
                      <table className="tbl" style={{ margin: '0 -16px -14px', width: 'calc(100% + 32px)' }}>
                        <thead>
                          <tr>
                            <th>#</th>
                            <th>Test</th>
                            <th>Scope</th>
                            <th>Verdict</th>
                            <th className="num">Time</th>
                          </tr>
                        </thead>
                        <tbody>
                          {testResults.map((t) => {
                            const isOpen = expanded.includes(t.testId);
                            const isPub = publicMap.get(t.testId);
                            return (
                              <Fragment key={t.testId}>
                                <tr
                                  className="clickable"
                                  onClick={() =>
                                    setExpanded((cur) =>
                                      cur.includes(t.testId)
                                        ? cur.filter((id) => id !== t.testId)
                                        : [...cur, t.testId],
                                    )
                                  }
                                >
                                  <td className="mono dim">{t.displayOrder}</td>
                                  <td>
                                    <span style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>
                                      {isOpen ? <ChevronDown /> : <ChevronRight />}
                                      {t.testName || `Test ${t.displayOrder}`}
                                    </span>
                                  </td>
                                  <td className="dim small">
                                    {isPub === undefined ? '—' : isPub ? 'Public' : 'Hidden'}
                                  </td>
                                  <td>
                                    <TestPill status={t.status} />
                                  </td>
                                  <td className="num mono dim small">
                                    {t.executionTimeMs == null ? '—' : `${t.executionTimeMs} ms`}
                                  </td>
                                </tr>
                                {isOpen && (
                                  <tr>
                                    <td
                                      colSpan={5}
                                      style={{
                                        padding: '12px 16px',
                                        background: 'color-mix(in srgb, var(--panel-2) 60%, transparent)',
                                        borderBottom: '1px solid var(--line-soft)',
                                      }}
                                    >
                                      <div className="submitgrid">
                                        <div>
                                          <div className="iolabel">Input</div>
                                          <div className="io">{t.input || '(no input)'}</div>
                                        </div>
                                        <div>
                                          <div className="iolabel">Expected</div>
                                          <div className="io">{t.expectedOutput}</div>
                                        </div>
                                        <div>
                                          <div className="iolabel">Actual</div>
                                          <div className="io">{t.actualOutput ?? '—'}</div>
                                        </div>
                                      </div>
                                      {t.stderr && (
                                        <div style={{ marginTop: '8px' }}>
                                          <div className="iolabel" style={{ color: 'var(--ce)' }}>
                                            Stderr
                                          </div>
                                          <div className="io io-err">{t.stderr}</div>
                                        </div>
                                      )}
                                    </td>
                                  </tr>
                                )}
                              </Fragment>
                            );
                          })}
                        </tbody>
                      </table>
                    )}
                  </>
                )}
              </div>
            )}
          </div>

          {/* Test-run history */}
          <div className="card">
            <div className="cardhead">
              <h2 className="cardtitle">Test-run history</h2>
              <span className="spacer" />
              <span className="mono dim small">{runs.length} runs</span>
            </div>
            {runs.length === 0 ? (
              <Empty icon={<Lamp size={20} />}>No test runs yet.</Empty>
            ) : (
              <table className="tbl">
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Language</th>
                    <th>Status</th>
                    <th className="num">Grade</th>
                    <th>When</th>
                    <th className="num">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {runs.map((r) => (
                    <tr
                      key={r.submissionId}
                      className="clickable"
                      style={
                        r.submissionId === activeId
                          ? { background: 'color-mix(in srgb, var(--amber) 8%, transparent)' }
                          : undefined
                      }
                      onClick={() => selectRun(r)}
                    >
                      <td className="mono dim">#{r.attemptNumber}</td>
                      <td className="mono small">{langLabel(r.programmingLanguage ?? 'JAVA')}</td>
                      <td>
                        <SubPill status={r.status} />
                      </td>
                      <td className="num mono">
                        <GradeCell grade={r.grade} />
                      </td>
                      <td className="dim small">{fmtAgo(r.submittedAt)}</td>
                      <td className="num" onClick={(e) => e.stopPropagation()}>
                        <button
                          className="btn btn-ghost btn-sm"
                          onClick={() => loadRunIntoEditor(r)}
                        >
                          Load code
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
