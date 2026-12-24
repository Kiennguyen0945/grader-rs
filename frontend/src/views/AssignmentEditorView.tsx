import { useEffect, useState } from 'react';
import { CodeEditor } from '../components/CodeEditor';
import {
  AsgPill,
  COMPARISON_MODES,
  Lamp,
  Terminal,
  comparisonModeMeta,
} from '../components/SharedUI';
import { useToast } from '../components/Toasts';
import { useAuth } from '../state/auth';
import { useSetCrumb } from '../state/crumb';
import { data } from '../data';
import { navigate } from '../router';
import type {
  AssignmentStatus,
  AssignmentUpsertPayload,
  ComparisonMode,
  Course,
  ProgrammingLanguage,
} from '../types';

const AVAILABLE_LANGUAGES: { value: ProgrammingLanguage; label: string }[] = [
  { value: 'JAVA', label: 'Java' },
  { value: 'PYTHON', label: 'Python' },
];

const STARTER_EXAMPLES = {
  JAVA_STANDALONE: `import java.util.*;

public class Main {
  public static void main(String[] args) {
    Scanner sc = new Scanner(System.in);
    // TODO: read input and print result
  }
}
`,
  JAVA_DRIVER: `class Solution {
  // Implement the required methods or classes here.
  public static int solve(int n) {
    // TODO
    return 0;
  }
}
`,
  PYTHON_STANDALONE: `import sys


def main():
    data = sys.stdin.read().strip().split()
    # TODO: compute and print result


if __name__ == "__main__":
    main()
`,
  PYTHON_DRIVER: `def solve(n):
    # TODO: implement and return the result
    return 0
`,
};

const DRIVER_EXAMPLES = {
  JAVA: `import java.util.*;

public class Main {
  public static void main(String[] args) {
    Scanner sc = new Scanner(System.in);
    int n = sc.nextInt();
    System.out.println(Solution.solve(n));
  }
}
`,
  PYTHON: `import solution


def main():
    n = int(input().strip())
    print(solution.solve(n))


if __name__ == "__main__":
    main()
`,
};

type Props = { mode: 'create'; courseId: number } | { mode: 'edit'; assignmentId: number };

/** ISO → value for <input type="datetime-local"> */
function toLocalInput(iso?: string | null): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** <input type="datetime-local"> → LocalDateTime string the backend accepts */
function fromLocalInput(value: string): string | null {
  if (!value) return null;
  return value.length === 16 ? `${value}:00` : value;
}

export function AssignmentEditorView(props: Props) {
  const { session } = useAuth();
  const { push } = useToast();
  const [courses, setCourses] = useState<Course[]>([]);
  const [courseId, setCourseId] = useState<number>(props.mode === 'create' ? props.courseId : 0);
  const [code, setCode] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [submissionLimit, setSubmissionLimit] = useState('3');
  const [opening, setOpening] = useState('');
  const [closing, setClosing] = useState('');
  const [allowedLanguages, setAllowedLanguages] = useState<ProgrammingLanguage[]>(['JAVA']);
  const [comparisonMode, setComparisonMode] = useState<ComparisonMode>('NORMALIZED_LINES');
  const [starterCode, setStarterCode] = useState('');
  const [driverCode, setDriverCode] = useState('');
  const [codeTab, setCodeTab] = useState<'starter' | 'driver'>('starter');
  const [testCount, setTestCount] = useState(0);
  const [status, setStatus] = useState<AssignmentStatus>('DRAFT');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [note, setNote] = useState('');

  const assignmentId = props.mode === 'edit' ? props.assignmentId : null;
  useSetCrumb(
    ['Teaching', 'Courses'],
    props.mode === 'create' ? 'New assignment' : `Edit ${code || 'assignment'}`,
  );

  useEffect(() => {
    let alive = true;
    (async () => {
      try {
        const list = await data.courses();
        if (!alive) return;
        setCourses(list);
        if (props.mode === 'edit') {
          const detail = await data.assignment(props.assignmentId);
          if (!alive) return;
          setCourseId(detail.courseId);
          setCode(detail.code);
          setTitle(detail.title);
          setDescription(detail.description ?? '');
          setSubmissionLimit(String(detail.submissionLimit ?? 3));
          setOpening(toLocalInput(detail.openingTime));
          setClosing(toLocalInput(detail.closingTime));
          setAllowedLanguages(
            detail.allowedLanguages && detail.allowedLanguages.length > 0 ? detail.allowedLanguages : ['JAVA'],
          );
          setComparisonMode(detail.comparisonMode ?? 'NORMALIZED_LINES');
          setStarterCode(detail.starterCode ?? '');
          setDriverCode(detail.driverCode ?? '');
          setStatus(detail.assignmentStatus);
          const siblings = await data.assignments(detail.courseId).catch(() => []);
          if (alive) setTestCount(siblings.find((a) => a.id === detail.id)?.testCount ?? 0);
        } else if (list.length > 0) {
          setCourseId((current) => current || list[0].id);
        }
      } catch (err: any) {
        if (alive) setError(err?.message || 'Could not load the assignment.');
      } finally {
        if (alive) setLoading(false);
      }
    })();
    return () => {
      alive = false;
    };
  }, [props]);

  const hasStarter = starterCode.trim().length > 0;
  const hasDriver = driverCode.trim().length > 0;
  const isMultiLang = allowedLanguages.length > 1;
  const driverMultiLangError = hasDriver && isMultiLang;
  const starterMultiLangWarning = !driverMultiLangError && hasStarter && isMultiLang;

  const primaryLang = (allowedLanguages[0] ?? 'JAVA').toUpperCase();
  const isPython = primaryLang === 'PYTHON';
  const starterFilename = hasDriver
    ? isPython
      ? 'solution.py'
      : 'Solution.java'
    : isPython
      ? 'main.py'
      : 'Main.java';
  const driverFilename = isPython ? 'main.py' : 'Main.java';
  const activeMode = comparisonModeMeta(comparisonMode);

  function insertStarterExample() {
    if (isPython) {
      setStarterCode(hasDriver ? STARTER_EXAMPLES.PYTHON_DRIVER : STARTER_EXAMPLES.PYTHON_STANDALONE);
    } else {
      setStarterCode(hasDriver ? STARTER_EXAMPLES.JAVA_DRIVER : STARTER_EXAMPLES.JAVA_STANDALONE);
    }
  }

  function insertDriverExample() {
    setDriverCode(isPython ? DRIVER_EXAMPLES.PYTHON : DRIVER_EXAMPLES.JAVA);
  }

  async function save(nextStatus: AssignmentStatus) {
    setError('');
    setNote('');
    if (!code.trim() || !title.trim()) {
      setError('Code and title are required.');
      return;
    }
    if (allowedLanguages.length === 0) {
      setError('Select at least one programming language.');
      return;
    }
    if (driverMultiLangError) {
      setError('Driver code is single-language. Select only one language, or clear driver code.');
      return;
    }
    if (opening && closing && new Date(closing) <= new Date(opening)) {
      setError('Closing time must be after opening time.');
      return;
    }
    setSaving(true);
    try {
      const body: AssignmentUpsertPayload = {
        code: code.trim(),
        title: title.trim(),
        assignmentStatus: nextStatus,
        description: description.trim() || null,
        submissionLimit: Number(submissionLimit) || 3,
        openingTime: fromLocalInput(opening),
        closingTime: fromLocalInput(closing),
        allowedLanguages,
        comparisonMode,
        starterCode: props.mode === 'create' ? (hasStarter ? starterCode : null) : (hasStarter ? starterCode : ''),
        driverCode: props.mode === 'create' ? (hasDriver ? driverCode : null) : (hasDriver ? driverCode : ''),
      };
      if (props.mode === 'create') {
        if (!session?.userId) throw new Error('Missing user id in the session token.');
        const created = await data.createAssignment(courseId, { ...body, userId: session.userId });
        push('Assignment created — add test cases to start grading.', 'ok');
        navigate(`/teach/assignments/${created.id}/tests`);
        return;
      }
      const updated = await data.updateAssignment(props.assignmentId, body);
      setStatus(updated.assignmentStatus);
      setNote(
        nextStatus === 'PUBLISHED'
          ? 'Published. Students can see it now.'
          : nextStatus === 'CLOSED'
            ? 'Assignment closed. New submissions are blocked.'
            : 'Saved as draft.',
      );
    } catch (err: any) {
      setError(err?.message || 'Could not save the assignment.');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (props.mode !== 'edit') return;
    if (!window.confirm('Delete this assignment and its test cases?')) return;
    setSaving(true);
    try {
      await data.deleteAssignment(props.assignmentId);
      navigate(`/teach/courses/${courseId}`);
    } catch (err: any) {
      setError(err?.message || 'Could not delete the assignment.');
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return (
      <section className="screen on" id="scr-editor">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Loading assignment…
        </div>
      </section>
    );
  }

  return (
    <section className="screen on" id="scr-editor">
      <span className="kicker">
        {props.mode === 'create' ? 'new assignment' : `editing · ${status.toLowerCase()}`}
      </span>
      <h1 className="pagetitle" style={{ margin: '6px 0 2px' }}>
        {props.mode === 'create' ? 'New assignment' : title || 'Untitled assignment'}
      </h1>
      <div className="toolbar" style={{ marginTop: '10px' }}>
        <button className="btn btn-ghost btn-sm" onClick={() => navigate(`/teach/courses/${courseId}`)}>
          ← Back to course
        </button>
        <span className="spacer" />
        {assignmentId !== null && (
          <>
            <button
              className="btn btn-sec btn-sm"
              onClick={() => navigate(`/teach/assignments/${assignmentId}/tests`)}
            >
              Manage test cases
            </button>
            <button
              className="btn btn-sec btn-sm"
              onClick={() => navigate(`/teach/assignments/${assignmentId}/submissions`)}
            >
              Submissions
            </button>
          </>
        )}
      </div>

      {error && (
        <div className="notice red" style={{ marginBottom: '16px' }}>
          <Terminal />
          <span>{error}</span>
        </div>
      )}
      {note && (
        <div className="notice amber" style={{ marginBottom: '16px' }}>
          <Lamp />
          <span>{note}</span>
        </div>
      )}

      <div className="grid2">
        <div className="card pad">
          <div className="grid3">
            <div className="field">
              <label htmlFor="ed-code">Code</label>
              <input
                id="ed-code"
                type="text"
                value={code}
                placeholder="LAB 5"
                onChange={(e) => setCode(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="ed-course">Course</label>
              <select
                id="ed-course"
                value={courseId}
                disabled={props.mode === 'edit'}
                onChange={(e) => setCourseId(Number(e.target.value))}
              >
                {courses.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.code} — {c.courseName}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label>Languages</label>
              <div className="lang-checks">
                {AVAILABLE_LANGUAGES.map((lang) => {
                  const checked = allowedLanguages.includes(lang.value);
                  return (
                    <label key={lang.value} className={checked ? 'lang-check on' : 'lang-check'}>
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() =>
                          setAllowedLanguages((prev) =>
                            prev.includes(lang.value)
                              ? prev.filter((item) => item !== lang.value)
                              : [...prev, lang.value],
                          )
                        }
                      />
                      {lang.label}
                    </label>
                  );
                })}
              </div>
            </div>
          </div>

          <div className="field">
            <label htmlFor="ed-title">Title</label>
            <input
              id="ed-title"
              type="text"
              value={title}
              placeholder="Linked list"
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>

          <div className="grid3">
            <div className="field">
              <label htmlFor="ed-opens">Opens</label>
              <input
                id="ed-opens"
                type="datetime-local"
                value={opening}
                onChange={(e) => setOpening(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="ed-closes">Closes</label>
              <input
                id="ed-closes"
                type="datetime-local"
                value={closing}
                onChange={(e) => setClosing(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="ed-limit">Attempt limit</label>
              <input
                id="ed-limit"
                type="number"
                min={1}
                value={submissionLimit}
                onChange={(e) => setSubmissionLimit(e.target.value)}
              />
            </div>
          </div>

          <div className="field">
            <label htmlFor="ed-desc">Description</label>
            <textarea
              id="ed-desc"
              rows={8}
              value={description}
              placeholder="What students must implement, with any constraints."
              onChange={(e) => setDescription(e.target.value)}
            />
            <div className="dim small" style={{ marginTop: '6px' }}>
              Plain text. Students see this on the assignment page once it is published.
            </div>
          </div>

          <hr className="ed-divider" />

          <div className="field">
            <label>Output comparison mode</label>
            <div className="mode-grid" role="radiogroup" aria-label="Output comparison mode">
              {COMPARISON_MODES.map((m) => {
                const selected = comparisonMode === m.value;
                return (
                  <button
                    key={m.value}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    className={selected ? 'mode-card on' : 'mode-card'}
                    onClick={() => setComparisonMode(m.value)}
                  >
                    <span className="mc-top">
                      <span className="mc-title">{m.label}</span>
                      <span className="mc-code">{m.value}</span>
                    </span>
                    <span className="mc-desc">{m.description}</span>
                  </button>
                );
              })}
            </div>
          </div>

          <hr className="ed-divider" />

          <div className="field" style={{ marginBottom: 0 }}>
            <div className="tabs" style={{ marginBottom: '12px' }}>
              <button
                type="button"
                className={codeTab === 'starter' ? 'tab on' : 'tab'}
                onClick={() => setCodeTab('starter')}
              >
                Starter code
                <span className="cnt">{hasStarter ? 'set' : 'optional'}</span>
              </button>
              <button
                type="button"
                className={codeTab === 'driver' ? 'tab on' : 'tab'}
                onClick={() => setCodeTab('driver')}
              >
                Driver code
                <span className="cnt">{hasDriver ? 'set' : 'optional'}</span>
              </button>
            </div>

            {driverMultiLangError && (
              <div className="notice red" style={{ marginBottom: '12px' }}>
                <Terminal />
                <span>
                  Driver code is single-language. Select only one language, or clear driver code.
                </span>
              </div>
            )}

            {starterMultiLangWarning && (
              <div className="notice amber" style={{ marginBottom: '12px' }}>
                <Lamp />
                <span>
                  Starter code is shared across all selected languages. Students choosing another
                  language will see this same template.
                </span>
              </div>
            )}

            {codeTab === 'starter' ? (
              <>
                <CodeEditor
                  id="ed-starter"
                  value={starterCode}
                  onChange={setStarterCode}
                  filename={starterFilename}
                  visibility="public"
                  visibilityLabel="shown to students"
                  placeholder="Optional starter template pre-filled in the student's editor…"
                  onInsertTemplate={insertStarterExample}
                />
                <div className="dim small" style={{ marginTop: '8px' }}>
                  Pre-fills the student&apos;s workspace editor when they have no saved draft or
                  submission yet (and is restored when they click Reset). Leave empty to use the
                  built-in language template.
                </div>
              </>
            ) : (
              <>
                <CodeEditor
                  id="ed-driver"
                  value={driverCode}
                  onChange={setDriverCode}
                  filename={driverFilename}
                  visibility="private"
                  visibilityLabel="hidden from students"
                  placeholder="Optional hidden test harness that invokes the student's code…"
                  onInsertTemplate={insertDriverExample}
                />
                <div className="dim small" style={{ marginTop: '8px' }}>
                  {isPython ? (
                    <>
                      Executed as <span className="mono">main.py</span> alongside the student&apos;s{' '}
                      <span className="mono">solution.py</span>. Import their code with{' '}
                      <span className="mono">import solution</span>. Never sent to students.
                    </>
                  ) : (
                    <>
                      Compiled as <span className="mono">Main.java</span> alongside the student&apos;s{' '}
                      <span className="mono">Solution.java</span> (both in the same package) and run
                      via <span className="mono">java Main</span>. Never sent to students.
                    </>
                  )}
                </div>
              </>
            )}
          </div>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
          <div className="card pad">
            <div
              className="cardhead"
              style={{ padding: 0, border: 'none', marginBottom: '12px' }}
            >
              <h2 className="cardtitle">Status</h2>
              <span className="spacer" />
              <AsgPill status={status} />
            </div>
            {status === 'DRAFT' && (
              <p className="dim small" style={{ marginBottom: '12px' }}>
                Drafts are hidden from students. Publish when at least one test case exists.
              </p>
            )}
            <button
              className="btn btn-sec"
              style={{ width: '100%', marginBottom: '9px' }}
              disabled={saving || driverMultiLangError}
              onClick={() => save('DRAFT')}
            >
              {saving ? <span className="spin" /> : null}{' '}
              {props.mode === 'create' ? 'Save draft & add tests' : 'Save draft'}
            </button>
            <button
              className="btn btn-primary"
              style={{ width: '100%' }}
              disabled={saving || driverMultiLangError}
              onClick={() => save('PUBLISHED')}
            >
              {props.mode === 'create' ? 'Publish & add tests' : 'Publish to students'}
            </button>
            {props.mode === 'edit' && status === 'PUBLISHED' && (
              <button
                className="btn btn-sec btn-sm"
                style={{ width: '100%', marginTop: '9px' }}
                disabled={saving || driverMultiLangError}
                onClick={() => save('CLOSED')}
              >
                Close assignment
              </button>
            )}
            {testCount === 0 && (
              <p className="dim small" style={{ marginTop: '10px' }}>
                This assignment has 0 test cases. Publishing without tests will be flagged.
              </p>
            )}
            {assignmentId !== null && (
              <button
                className="btn btn-ghost btn-sm"
                style={{ width: '100%', marginTop: '14px', color: 'var(--err)' }}
                disabled={saving}
                onClick={remove}
              >
                Delete assignment
              </button>
            )}
          </div>

          <div className="card pad">
            <h2 className="cardtitle" style={{ marginBottom: '10px' }}>
              Grading setup
            </h2>
            <div className="ws-ruled">
              <span className="k">Comparison</span>
              <span className="v">{activeMode.label}</span>
            </div>
            <div className="ws-ruled">
              <span className="k">Starter code</span>
              <span className="v">{hasStarter ? 'Custom' : 'Default'}</span>
            </div>
            <div className="ws-ruled">
              <span className="k">Driver code</span>
              <span className="v">{hasDriver ? 'Hidden harness' : 'Standalone'}</span>
            </div>
          </div>

          <div className="card pad">
            <h2 className="cardtitle" style={{ marginBottom: '10px' }}>
              Test cases
            </h2>
            <p className="dim small">
              {testCount} test case{testCount === 1 ? '' : 's'} attached to this assignment.
            </p>
            {assignmentId !== null ? (
              <button
                className="btn btn-sec btn-sm"
                style={{ width: '100%', marginTop: '10px' }}
                onClick={() => navigate(`/teach/assignments/${assignmentId}/tests`)}
              >
                Open test cases
              </button>
            ) : (
              <p className="dim small" style={{ marginTop: '10px' }}>
                After saving, you&apos;ll be taken straight to the test cases page.
              </p>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
