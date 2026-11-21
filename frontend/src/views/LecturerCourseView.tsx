import React, { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import {
  AsgPill,
  Avatar,
  Countdown,
  Empty,
  Lamp,
  Search,
  Terminal,
  Trophy,
  displayName,
  fmtShort,
} from '../components/SharedUI';
import { LeaderboardPanel } from '../components/LeaderboardPanel';
import { useSetCrumb } from '../state/crumb';
import { useToast } from '../components/Toasts';
import { data } from '../data';
import { navigate, useHashQuery } from '../router';
import type { AssignmentSummary, Course, CourseMember, LeaderboardRow, User } from '../types';

type LecturerTab = 'overview' | 'assignments' | 'leaderboard' | 'members' | 'settings';

export function LecturerCourseView({ courseId }: { courseId: number }) {
  const { push } = useToast();
  const hashQuery = useHashQuery();
  const [course, setCourse] = useState<Course | null>(null);
  const [assignments, setAssignments] = useState<AssignmentSummary[]>([]);
  const [members, setMembers] = useState<CourseMember[]>([]);
  const [boardPreview, setBoardPreview] = useState<LeaderboardRow[]>([]);
  const [tab, setTab] = useState<LecturerTab>(() => {
    const t = hashQuery.get('tab');
    return t === 'overview' || t === 'assignments' || t === 'leaderboard' || t === 'members' || t === 'settings'
      ? t
      : 'assignments';
  });
  const [query, setQuery] = useState('');
  const [memberQuery, setMemberQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [exportingCourse, setExportingCourse] = useState(false);
  const [exportingAssignmentId, setExportingAssignmentId] = useState<number | null>(null);
  const [error, setError] = useState('');

  // Enroll student modal state
  const [enrollOpen, setEnrollOpen] = useState(false);
  const [allUsers, setAllUsers] = useState<User[]>([]);
  const [usersLoading, setUsersLoading] = useState(false);
  const [selectedUserId, setSelectedUserId] = useState('');
  const [enrolling, setEnrolling] = useState(false);

  // Settings form state
  const [editName, setEditName] = useState('');
  const [editDesc, setEditDesc] = useState('');
  const [savingSettings, setSavingSettings] = useState(false);
  const [deletingCourse, setDeletingCourse] = useState(false);

  useSetCrumb(['Teaching', 'Courses'], course?.code ?? `Course #${courseId}`);

  const queryTab = hashQuery.get('tab');
  useEffect(() => {
    if (
      queryTab === 'overview' ||
      queryTab === 'assignments' ||
      queryTab === 'leaderboard' ||
      queryTab === 'members' ||
      queryTab === 'settings'
    ) {
      setTab(queryTab);
    }
  }, [queryTab]);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    (async () => {
      try {
        const [c, list, people, lb] = await Promise.all([
          data.course(courseId),
          data.assignments(courseId),
          data.members(courseId).catch(() => []),
          data.leaderboard(courseId).catch(() => []),
        ]);
        if (!alive) return;
        setCourse(c);
        setEditName(c.courseName);
        setEditDesc(c.description ?? '');
        setAssignments(list);
        setMembers(people);
        setBoardPreview(lb);
        setError('');
      } catch (err: any) {
        if (alive) setError(err?.message || 'Could not load this course.');
      } finally {
        if (alive) setLoading(false);
      }
    })();
    return () => {
      alive = false;
    };
  }, [courseId]);

  const rows = useMemo(() => {
    const q = query.trim().toLowerCase();
    return assignments
      .filter((a) => `${a.code} ${a.title} ${a.assignmentStatus}`.toLowerCase().includes(q))
      .sort((a, b) => new Date(b.openingTime ?? 0).getTime() - new Date(a.openingTime ?? 0).getTime());
  }, [assignments, query]);

  const students = useMemo(() => members.filter((m) => m.role === 'STUDENT'), [members]);
  const published = useMemo(() => assignments.filter((a) => a.assignmentStatus === 'PUBLISHED'), [assignments]);
  const testTotal = useMemo(() => assignments.reduce((sum, a) => sum + (a.testCount ?? 0), 0), [assignments]);

  const filteredMembers = useMemo(() => {
    const q = memberQuery.trim().toLowerCase();
    if (!q) return members;
    return members.filter((m) => `${displayName(m.username)} ${m.username} ${m.role}`.toLowerCase().includes(q));
  }, [members, memberQuery]);

  const unenrolledStudents = useMemo(() => {
    const enrolledIds = new Set(members.map((m) => m.id));
    return allUsers
      .filter((u) => u.role === 'STUDENT' && !enrolledIds.has(u.id))
      .sort((a, b) => a.username.localeCompare(b.username));
  }, [allUsers, members]);

  async function openEnrollModal() {
    setEnrollOpen(true);
    setSelectedUserId('');
    setUsersLoading(true);
    try {
      const list = await data.users();
      setAllUsers(list);
    } catch (err: any) {
      push(err?.message || 'Could not load users.', 'err');
    } finally {
      setUsersLoading(false);
    }
  }

  async function handleEnrollSubmit(e: React.FormEvent) {
    e.preventDefault();
    const uid = Number(selectedUserId);
    if (!uid || enrolling) return;
    setEnrolling(true);
    try {
      const updated = await data.enrollMember(courseId, uid);
      setMembers(updated);
      data.leaderboard(courseId).then(setBoardPreview).catch(() => {});
      push('Student enrolled in course.', 'ok');
      setEnrollOpen(false);
    } catch (err: any) {
      push(err?.message || 'Could not enroll student.', 'err');
    } finally {
      setEnrolling(false);
    }
  }

  async function handleExportCourse() {
    if (!course || exportingCourse) return;
    setExportingCourse(true);
    try {
      const filename = await data.exportCourseResultsCsv(course.id, course.code);
      push(`Exported ${filename}`, 'ok');
    } catch (err: any) {
      push(err?.message || 'Could not export course results.', 'err');
    } finally {
      setExportingCourse(false);
    }
  }

  async function handleExportAssignment(a: AssignmentSummary) {
    if (exportingAssignmentId !== null) return;
    setExportingAssignmentId(a.id);
    try {
      const filename = await data.exportAssignmentResultsCsv(a.id, `${course?.code ?? 'course'}_${a.code}`);
      push(`Exported ${filename}`, 'ok');
    } catch (err: any) {
      push(err?.message || 'Could not export assignment results.', 'err');
    } finally {
      setExportingAssignmentId(null);
    }
  }

  async function handleLeaderboardExport(assignmentId: number | null) {
    if (assignmentId == null) {
      await handleExportCourse();
      return;
    }
    const target = assignments.find((a) => a.id === assignmentId);
    if (target) {
      await handleExportAssignment(target);
    }
  }

  async function handleSaveSettings(e: React.FormEvent) {
    e.preventDefault();
    if (!course || savingSettings) return;
    setSavingSettings(true);
    try {
      const updated = await data.updateCourse(course.id, {
        courseName: editName.trim(),
        description: editDesc.trim(),
      });
      setCourse(updated);
      push('Course settings saved.', 'ok');
    } catch (err: any) {
      push(err?.message || 'Could not save course settings.', 'err');
    } finally {
      setSavingSettings(false);
    }
  }

  async function handleDeleteCourse() {
    if (!course || deletingCourse) return;
    if (!window.confirm(`Delete ${course.code} (${course.courseName})? This cannot be undone.`)) return;
    setDeletingCourse(true);
    try {
      await data.deleteCourse(course.id);
      push(`Course ${course.code} deleted.`, 'ok');
      navigate('/teach/courses');
    } catch (err: any) {
      push(err?.message || 'Could not delete course.', 'err');
      setDeletingCourse(false);
    }
  }

  if (loading) {
    return (
      <section className="screen on" id="scr-course">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Opening course…
        </div>
      </section>
    );
  }

  if (error || !course) {
    return (
      <section className="screen on" id="scr-course">
        <div className="card pad">
          <p>{error || 'Course not found.'}</p>
          <button
            className="btn btn-sec btn-sm"
            style={{ marginTop: '12px' }}
            onClick={() => navigate('/teach/courses')}
          >
            Back to courses
          </button>
        </div>
      </section>
    );
  }

  const switchTab = (next: LecturerTab) => {
    setTab(next);
    navigate(`/teach/courses/${course.id}?tab=${next}`);
  };

  const tabBtn = (key: LecturerTab, label: string, count?: number) => (
    <button className={tab === key ? 'tab on' : 'tab'} onClick={() => switchTab(key)}>
      {label}
      {typeof count === 'number' && <span className="cnt">{count}</span>}
    </button>
  );

  return (
    <section className="screen on" id="scr-course">
      <span className="kicker">{course.code} · teaching</span>
      <div style={{ display: 'flex', alignItems: 'flex-start', gap: '12px', flexWrap: 'wrap' }}>
        <h1 className="pagetitle" style={{ margin: '6px 0 4px' }}>
          {course.courseName}
        </h1>
        <span className="spacer" style={{ marginLeft: 'auto' }} />
        <div style={{ display: 'flex', gap: '8px', alignItems: 'center', marginTop: '4px' }}>
          <button className="btn btn-sec" onClick={handleExportCourse} disabled={exportingCourse}>
            {exportingCourse ? 'Exporting…' : 'Export Course CSV'}
          </button>
          <button
            className="btn btn-primary"
            onClick={() => navigate(`/teach/courses/${course.id}/assignments/new`)}
          >
            + New assignment
          </button>
        </div>
      </div>
      <p className="mut" style={{ marginBottom: '14px' }}>
        {course.description || 'No description provided.'}
      </p>

      <div className="tabs">
        {tabBtn('overview', 'Overview')}
        {tabBtn('assignments', 'Assignments', assignments.length)}
        {tabBtn('leaderboard', 'Leaderboard', boardPreview.length)}
        {tabBtn('members', 'Members', members.length)}
        {tabBtn('settings', 'Settings')}
      </div>

      {tab === 'overview' && (
        <>
          <div className="stats">
            <div className="stat">
              <div className="sv">{assignments.length}</div>
              <div className="sl">Assignments</div>
            </div>
            <div className="stat">
              <div className="sv">{published.length}</div>
              <div className="sl">Published</div>
            </div>
            <div className="stat">
              <div className="sv">{testTotal}</div>
              <div className="sl">Test cases</div>
            </div>
            <div className="stat">
              <div className="sv">{students.length}</div>
              <div className="sl">Students</div>
            </div>
          </div>

          <div className="grid2">
            <div className="card">
              <div className="cardhead">
                <h2 className="cardtitle">Assignments at a glance</h2>
                <span className="spacer" />
                <button className="btn btn-ghost btn-sm" onClick={() => switchTab('assignments')}>
                  Manage all →
                </button>
              </div>
              {assignments.length === 0 ? (
                <Empty icon={<Lamp size={22} />}>
                  No assignments yet. Create the first assignment for {course.code}.
                </Empty>
              ) : (
                <table className="tbl hoverable">
                  <tbody>
                    {assignments.slice(0, 6).map((a) => (
                      <tr
                        key={a.id}
                        className="clickable"
                        onClick={() => navigate(`/teach/assignments/${a.id}/submissions`)}
                      >
                        <td className="mono dim">{a.code}</td>
                        <td>
                          <b>{a.title}</b>
                        </td>
                        <td>
                          <AsgPill status={a.assignmentStatus} />
                        </td>
                        <td className="num mut small">
                          {a.assignmentStatus === 'DRAFT' ? '—' : fmtShort(a.closingTime)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>

            <div className="card pad">
              <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '10px' }}>
                <span className="livedot" />
                <h2 className="cardtitle">Leaderboard</h2>
                <span className="spacer" />
                <span className="mono dim small">{course.code}</span>
              </div>
              {boardPreview.length === 0 ? (
                <p className="dim small">Rankings appear once students enroll and submit.</p>
              ) : (
                boardPreview.slice(0, 5).map((row) => (
                  <div key={row.username} className="lb-row">
                    <span className="lb-rank">{row.rank}</span>
                    <Avatar name={row.name} size={26} radius={7} />
                    <span style={{ fontSize: '13.5px' }}>{row.name}</span>
                    <span className="lb-score">{row.score.toFixed(1)}</span>
                  </div>
                ))
              )}
              <button
                className="btn btn-sec btn-sm"
                style={{ width: '100%', marginTop: '12px' }}
                onClick={() => switchTab('leaderboard')}
              >
                <Trophy /> View full leaderboard
              </button>
            </div>
          </div>
        </>
      )}

      {tab === 'assignments' && (
        <>
          <div className="toolbar">
            <div className="searchbox" style={{ width: '290px' }}>
              <Search />
              <input
                placeholder="Search code, title, status…"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
            </div>
          </div>

          <div className="card">
            <div className="cardhead">
              <h2 className="cardtitle">Assignments</h2>
              <span className="spacer" />
              <span className="mono dim small">{rows.length}</span>
            </div>
            {rows.length === 0 ? (
              <Empty icon={<Lamp size={22} />}>
                Nothing here yet. Create the first assignment for {course.code}.
              </Empty>
            ) : (
              <table className="tbl hoverable">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Title</th>
                    <th>Status</th>
                    <th>Opens</th>
                    <th>Closes</th>
                    <th className="num">Tests</th>
                    <th className="num">Subs</th>
                    <th className="num">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((a) => (
                    <tr key={a.id}>
                      <td className="mono">{a.code}</td>
                      <td>
                        {a.title}
                        {a.assignmentStatus === 'PUBLISHED' &&
                          a.closingTime &&
                          new Date(a.closingTime).getTime() > Date.now() && (
                            <div className="dim small">
                              closes in <Countdown until={a.closingTime} />
                            </div>
                          )}
                      </td>
                      <td>
                        <AsgPill status={a.assignmentStatus} />
                      </td>
                      <td className="dim small">{fmtShort(a.openingTime)}</td>
                      <td className="dim small">{fmtShort(a.closingTime)}</td>
                      <td className="num mono">{a.testCount ?? 0}</td>
                      <td className="num mono">{a.submissionCount ?? 0}</td>
                      <td className="num">
                        <span className="rowactions">
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => navigate(`/teach/assignments/${a.id}/edit`)}
                          >
                            Edit
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => navigate(`/teach/assignments/${a.id}/tests`)}
                          >
                            Tests
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => navigate(`/teach/assignments/${a.id}/submissions`)}
                          >
                            Submissions
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => handleExportAssignment(a)}
                            disabled={exportingAssignmentId === a.id}
                          >
                            {exportingAssignmentId === a.id ? 'Exporting…' : 'CSV'}
                          </button>
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </>
      )}

      {tab === 'leaderboard' && (
        <LeaderboardPanel
          courseId={courseId}
          assignments={assignments}
          onExportCsv={handleLeaderboardExport}
          exportingCsv={exportingCourse || exportingAssignmentId !== null}
          onRowsLoaded={setBoardPreview}
        />
      )}

      {tab === 'members' && (
        <>
          <div className="toolbar">
            <div className="searchbox" style={{ width: '260px' }}>
              <Search />
              <input
                placeholder="Search members…"
                value={memberQuery}
                onChange={(e) => setMemberQuery(e.target.value)}
              />
            </div>
            <span className="spacer" />
            <span className="mut small mono">
              {students.length} STUDENT{students.length === 1 ? '' : 'S'} ENROLLED
            </span>
            <button className="btn btn-primary" onClick={openEnrollModal}>
              + Enroll student
            </button>
          </div>

          <div className="card">
            {filteredMembers.length === 0 ? (
              <Empty icon={<Terminal size={22} />}>
                {members.length === 0
                  ? 'Nobody is enrolled yet. Click "+ Enroll student" to add students.'
                  : 'No members match your search.'}
              </Empty>
            ) : (
              <table className="tbl hoverable">
                <thead>
                  <tr>
                    <th>User</th>
                    <th>Role</th>
                    <th>Username</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredMembers.map((m) => (
                    <tr key={m.id}>
                      <td>
                        <span style={{ display: 'inline-flex', alignItems: 'center', gap: '10px' }}>
                          <Avatar
                            name={displayName(m.username)}
                            size={28}
                            radius={8}
                            role={m.role === 'LECTURER' ? 'lecturer' : m.role === 'ADMIN' ? 'admin' : 'student'}
                          />
                          <b>{displayName(m.username)}</b>
                        </span>
                      </td>
                      <td>
                        <span className={`pill role-${m.role.toLowerCase()}`}>
                          <span className="dot" />
                          {m.role.toLowerCase()}
                        </span>
                      </td>
                      <td className="mono dim">@{m.username}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </>
      )}

      {tab === 'settings' && (
        <div className="card pad" style={{ maxWidth: '640px' }}>
          <h2 className="cardtitle" style={{ marginBottom: '16px' }}>
            Course settings
          </h2>
          <form onSubmit={handleSaveSettings}>
            <div className="field">
              <label>Course code</label>
              <input type="text" value={course.code} disabled />
            </div>
            <div className="field">
              <label htmlFor="cs-name">Course name</label>
              <input
                id="cs-name"
                type="text"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="cs-desc">Description</label>
              <textarea
                id="cs-desc"
                value={editDesc}
                onChange={(e) => setEditDesc(e.target.value)}
              />
            </div>
            <div style={{ display: 'flex', gap: '10px' }}>
              <button type="submit" className="btn btn-primary" disabled={savingSettings}>
                {savingSettings ? 'Saving…' : 'Save changes'}
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                onClick={() => {
                  setEditName(course.courseName);
                  setEditDesc(course.description ?? '');
                }}
              >
                Reset
              </button>
            </div>
          </form>

          <div style={{ marginTop: '26px', borderTop: '1px solid var(--line-soft)', paddingTop: '18px' }}>
            <h2 className="cardtitle" style={{ color: 'var(--err)', marginBottom: '6px' }}>
              Danger zone
            </h2>
            <p className="mut small" style={{ marginBottom: '12px' }}>
              Permanently deletes this course along with its enrollment links.
            </p>
            <button className="btn btn-danger" onClick={handleDeleteCourse} disabled={deletingCourse}>
              {deletingCourse ? 'Deleting…' : 'Delete course'}
            </button>
          </div>
        </div>
      )}

      {enrollOpen &&
        createPortal(
          <>
            <div className="overlay on" onClick={() => setEnrollOpen(false)} />
            <div className="modal on" role="dialog" aria-modal="true" aria-labelledby="enroll-title">
              <form onSubmit={handleEnrollSubmit}>
                <div className="mhead">
                  <h3 id="enroll-title">Enroll student in {course.code}</h3>
                  <button type="button" className="iconbtn" aria-label="Close" onClick={() => setEnrollOpen(false)}>
                    ✕
                  </button>
                </div>
                <div className="mbody">
                  {usersLoading ? (
                    <p className="mut small">
                      <span className="spin" /> Loading students…
                    </p>
                  ) : unenrolledStudents.length === 0 ? (
                    <p className="mut small">All existing student accounts are already enrolled in this course.</p>
                  ) : (
                    <div className="field" style={{ marginBottom: 0 }}>
                      <label htmlFor="enroll-select">Select student</label>
                      <select
                        id="enroll-select"
                        value={selectedUserId}
                        onChange={(e) => setSelectedUserId(e.target.value)}
                        required
                      >
                        <option value="">Choose a student…</option>
                        {unenrolledStudents.map((u) => (
                          <option key={u.id} value={u.id}>
                            {displayName(u.username)} (@{u.username})
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                </div>
                <div className="mfoot">
                  <button type="button" className="btn btn-ghost" onClick={() => setEnrollOpen(false)}>
                    Cancel
                  </button>
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={enrolling || !selectedUserId || unenrolledStudents.length === 0}
                  >
                    {enrolling ? 'Enrolling…' : 'Enroll student'}
                  </button>
                </div>
              </form>
            </div>
          </>,
          document.body,
        )}
    </section>
  );
}
