import React, { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { Avatar, Search, displayName } from './SharedUI';
import { useToast } from './Toasts';
import { data } from '../data';
import type { CourseMember, ImportMembersResult, User } from '../types';

export interface EnrollStudentsModalProps {
  open: boolean;
  courseId: number;
  courseCode: string;
  members: CourseMember[];
  onClose: () => void;
  onUpdated: (members: CourseMember[]) => void;
}

type ModalTab = 'username' | 'csv';

interface CsvPreviewRow {
  username: string;
  hasPassword: boolean;
}

function parseCsvPreview(text: string): CsvPreviewRow[] {
  const lines = text.replace(/^\uFEFF/, '').split(/\r?\n/);
  const rows: CsvPreviewRow[] = [];
  let checkedHeader = false;
  for (const raw of lines) {
    if (!raw.trim()) continue;
    const parts = raw.split(',');
    const strip = (s: string) => s.trim().replace(/^"(.*)"$/, '$1').replace(/""/g, '"').trim();
    const username = strip(parts[0] ?? '');
    const password = strip(parts[1] ?? '');
    if (!checkedHeader) {
      checkedHeader = true;
      const lower = username.toLowerCase();
      if (lower === 'username' || lower === 'student' || lower === 'student_id') continue;
    }
    if (username) {
      rows.push({ username, hasPassword: password.length > 0 });
    }
  }
  return rows;
}

function downloadSampleCsv(courseCode: string) {
  const sample = 'username,password\r\nstudent01,Pass123!\r\nstudent02,\r\nminh.tran,\r\n';
  const blob = new Blob([sample], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `${courseCode.toLowerCase()}_roster_sample.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function EnrollStudentsModal({
  open,
  courseId,
  courseCode,
  members,
  onClose,
  onUpdated,
}: EnrollStudentsModalProps) {
  const { push } = useToast();
  const [tab, setTab] = useState<ModalTab>('username');
  const [allUsers, setAllUsers] = useState<User[]>([]);
  const [usersLoading, setUsersLoading] = useState(false);

  // Tab 1: Add by Username
  const [usernameInput, setUsernameInput] = useState('');
  const [newPassword, setNewPassword] = useState('student123');
  const [busyUserId, setBusyUserId] = useState<number | null>(null);
  const [creating, setCreating] = useState(false);

  // Tab 2: Import CSV
  const [csvFile, setCsvFile] = useState<File | null>(null);
  const [csvPreview, setCsvPreview] = useState<CsvPreviewRow[]>([]);
  const [defaultPassword, setDefaultPassword] = useState('student123');
  const [importing, setImporting] = useState(false);
  const [importResult, setImportResult] = useState<ImportMembersResult | null>(null);

  useEffect(() => {
    if (!open) return;
    setTab('username');
    setUsernameInput('');
    setNewPassword('student123');
    setCsvFile(null);
    setCsvPreview([]);
    setDefaultPassword('student123');
    setImportResult(null);

    let alive = true;
    setUsersLoading(true);
    data
      .users()
      .then((list) => {
        if (alive) setAllUsers(list);
      })
      .catch(() => {})
      .finally(() => {
        if (alive) setUsersLoading(false);
      });

    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', onKey);
    return () => {
      alive = false;
      document.removeEventListener('keydown', onKey);
    };
  }, [open, onClose]);

  const enrolledIds = useMemo(() => new Set(members.map((m) => m.id)), [members]);
  const enrolledUsernames = useMemo(
    () => new Set(members.map((m) => m.username.toLowerCase())),
    [members],
  );

  const trimmed = usernameInput.trim();
  const queryLower = trimmed.toLowerCase();

  const exactExistingUser = useMemo(
    () => (trimmed ? allUsers.find((u) => u.username.toLowerCase() === queryLower) ?? null : null),
    [allUsers, trimmed, queryLower],
  );

  const matchingUnenrolled = useMemo(() => {
    if (!trimmed) return [];
    return allUsers
      .filter(
        (u) =>
          u.role === 'STUDENT' &&
          !enrolledIds.has(u.id) &&
          u.username.toLowerCase().includes(queryLower),
      )
      .sort((a, b) => {
        const aStarts = a.username.toLowerCase().startsWith(queryLower) ? 0 : 1;
        const bStarts = b.username.toLowerCase().startsWith(queryLower) ? 0 : 1;
        if (aStarts !== bStarts) return aStarts - bStarts;
        return a.username.localeCompare(b.username);
      })
      .slice(0, 6);
  }, [allUsers, enrolledIds, trimmed, queryLower]);

  if (!open) return null;

  async function handleEnrollExisting(user: User) {
    if (busyUserId !== null) return;
    setBusyUserId(user.id);
    try {
      const updated = await data.enrollMember(courseId, user.id);
      onUpdated(updated);
      push(`Enrolled @${user.username} in ${courseCode}.`, 'ok');
      setUsernameInput('');
    } catch (err: any) {
      push(err?.message || 'Could not enroll student.', 'err');
    } finally {
      setBusyUserId(null);
    }
  }

  async function handleCreateAndEnroll(e: React.FormEvent) {
    e.preventDefault();
    if (!trimmed || creating) return;
    const pw = newPassword.trim();
    if (!pw) {
      push('Please provide an initial password for the new student.', 'err');
      return;
    }
    setCreating(true);
    try {
      const created = await data.createStudent(trimmed, pw);
      setAllUsers((prev) => [...prev, created]);
      const updated = await data.enrollMember(courseId, created.id);
      onUpdated(updated);
      push(`Created & enrolled @${created.username} in ${courseCode}.`, 'ok');
      setUsernameInput('');
    } catch (err: any) {
      push(err?.message || 'Could not create and enroll student.', 'err');
    } finally {
      setCreating(false);
    }
  }

  async function handleCsvPick(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0] ?? null;
    setCsvFile(file);
    setImportResult(null);
    if (!file) {
      setCsvPreview([]);
      return;
    }
    try {
      const text = await file.text();
      setCsvPreview(parseCsvPreview(text));
    } catch {
      setCsvPreview([]);
    }
  }

  async function handleImportCsv(e: React.FormEvent) {
    e.preventDefault();
    if (!csvFile || importing) return;
    setImporting(true);
    try {
      const res = await data.importMembersCsv(courseId, csvFile, defaultPassword);
      setImportResult(res);
      onUpdated(res.members);
      push(
        `Imported CSV: ${res.enrolledCount} enrolled (${res.createdCount} new).`,
        res.errors.length > 0 ? 'info' : 'ok',
      );
    } catch (err: any) {
      push(err?.message || 'CSV import failed.', 'err');
    } finally {
      setImporting(false);
    }
  }

  const isExactAlreadyEnrolled = Boolean(trimmed && enrolledUsernames.has(queryLower));
  const isExactNonStudent = Boolean(exactExistingUser && exactExistingUser.role !== 'STUDENT');

  return createPortal(
    <>
      <div className="overlay on" onClick={onClose} />
      <div
        className="modal on"
        role="dialog"
        aria-modal="true"
        aria-labelledby="enroll-modal-title"
        style={{ width: 'min(540px, 94vw)' }}
      >
        <div className="mhead">
          <h3 id="enroll-modal-title">Enroll students · {courseCode}</h3>
          <button type="button" className="iconbtn" aria-label="Close" onClick={onClose}>
            ✕
          </button>
        </div>

        <div className="mbody">
          <div className="tabs" style={{ marginBottom: '14px' }}>
            <button
              type="button"
              className={tab === 'username' ? 'tab on' : 'tab'}
              onClick={() => setTab('username')}
            >
              Add by Username
            </button>
            <button
              type="button"
              className={tab === 'csv' ? 'tab on' : 'tab'}
              onClick={() => setTab('csv')}
            >
              Import CSV
            </button>
          </div>

          {tab === 'username' && (
            <div>
              <div className="field">
                <label htmlFor="enroll-username-search">Student username</label>
                <div className="searchbox">
                  <Search />
                  <input
                    id="enroll-username-search"
                    type="text"
                    placeholder="Type a username (e.g. alice or student01)…"
                    value={usernameInput}
                    onChange={(e) => setUsernameInput(e.target.value)}
                    autoFocus
                  />
                </div>
                <div className="hint">
                  Matches existing students automatically, or lets you create a new student account inline.
                </div>
              </div>

              {usersLoading && (
                <p className="mut small" style={{ marginBottom: '10px' }}>
                  <span className="spin" /> Loading student directory…
                </p>
              )}

              {isExactAlreadyEnrolled && (
                <div className="notice amber" style={{ marginBottom: '12px' }}>
                  <span>
                    <b>@{trimmed}</b> is already enrolled in {courseCode}.
                  </span>
                </div>
              )}

              {isExactNonStudent && (
                <div className="notice red" style={{ marginBottom: '12px' }}>
                  <span>
                    <b>@{exactExistingUser?.username}</b> is a {exactExistingUser?.role.toLowerCase()} account and cannot
                    be enrolled as a student.
                  </span>
                </div>
              )}

              {matchingUnenrolled.length > 0 && (
                <div style={{ marginBottom: '14px' }}>
                  <div className="iolabel" style={{ marginBottom: '6px' }}>
                    Existing students ({matchingUnenrolled.length})
                  </div>
                  <div
                    style={{
                      border: '1px solid var(--line-soft)',
                      borderRadius: '8px',
                      overflow: 'hidden',
                    }}
                  >
                    {matchingUnenrolled.map((u) => (
                      <div
                        key={u.id}
                        style={{
                          display: 'flex',
                          alignItems: 'center',
                          gap: '10px',
                          padding: '9px 12px',
                          borderBottom: '1px solid var(--line-soft)',
                          background: 'var(--bg-deep)',
                        }}
                      >
                        <Avatar name={displayName(u.username)} size={26} radius={7} />
                        <div style={{ minWidth: 0 }}>
                          <div style={{ fontSize: '13.5px', fontWeight: 600 }}>{displayName(u.username)}</div>
                          <div className="mono dim small">@{u.username}</div>
                        </div>
                        <button
                          type="button"
                          className="btn btn-sec btn-sm"
                          style={{ marginLeft: 'auto' }}
                          disabled={busyUserId !== null}
                          onClick={() => handleEnrollExisting(u)}
                        >
                          {busyUserId === u.id ? 'Enrolling…' : 'Enroll'}
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {trimmed && !exactExistingUser && !usersLoading && (
                <form
                  onSubmit={handleCreateAndEnroll}
                  style={{
                    border: '1px dashed var(--line)',
                    borderRadius: '10px',
                    padding: '14px',
                    background: 'var(--bg-deep)',
                  }}
                >
                  <div className="small" style={{ marginBottom: '10px' }}>
                    No existing account <b>@{trimmed}</b> found — create a new student account &amp; enroll:
                  </div>
                  <div className="field" style={{ marginBottom: '10px' }}>
                    <label htmlFor="new-student-pw">Initial password</label>
                    <input
                      id="new-student-pw"
                      type="text"
                      value={newPassword}
                      onChange={(e) => setNewPassword(e.target.value)}
                      required
                    />
                  </div>
                  <button type="submit" className="btn btn-primary btn-sm" disabled={creating}>
                    {creating ? 'Creating…' : `Create & enroll @${trimmed}`}
                  </button>
                </form>
              )}
            </div>
          )}

          {tab === 'csv' && (
            <form onSubmit={handleImportCsv}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '12px' }}>
                <span className="mut small">
                  Upload a 1- or 2-column CSV (<code>username</code> or <code>username,password</code>).
                </span>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  style={{ marginLeft: 'auto' }}
                  onClick={() => downloadSampleCsv(courseCode)}
                >
                  Download sample CSV
                </button>
              </div>

              <div className="field">
                <label htmlFor="csv-file-input">Roster CSV file</label>
                <input
                  id="csv-file-input"
                  type="file"
                  accept=".csv,text/csv"
                  onChange={handleCsvPick}
                  style={{
                    width: '100%',
                    padding: '8px 10px',
                    background: 'var(--bg-well)',
                    border: '1px solid var(--line)',
                    borderRadius: '8px',
                  }}
                />
              </div>

              <div className="field">
                <label htmlFor="csv-default-pw">Default initial password (for new students without a password)</label>
                <input
                  id="csv-default-pw"
                  type="text"
                  value={defaultPassword}
                  onChange={(e) => setDefaultPassword(e.target.value)}
                  placeholder="student123"
                />
                <div className="hint">Existing student accounts keep their current password unchanged.</div>
              </div>

              {csvPreview.length > 0 && (
                <div className="io" style={{ marginBottom: '14px', fontSize: '12px' }}>
                  <div className="iolabel">
                    Preview ({csvPreview.length} row{csvPreview.length === 1 ? '' : 's'} detected)
                  </div>
                  {csvPreview.slice(0, 5).map((r, idx) => (
                    <div key={`${r.username}-${idx}`} className="mono">
                      {idx + 1}. @{r.username}{' '}
                      <span className="dim">
                        ({r.hasPassword ? 'custom password' : 'default password if new'})
                      </span>
                    </div>
                  ))}
                  {csvPreview.length > 5 && (
                    <div className="dim small" style={{ marginTop: '4px' }}>
                      …and {csvPreview.length - 5} more
                    </div>
                  )}
                </div>
              )}

              {importResult && (
                <div
                  className={importResult.errors.length > 0 ? 'notice amber' : 'notice violet'}
                  style={{ marginBottom: '14px', flexDirection: 'column', gap: '6px' }}
                >
                  <div>
                    <b>Import complete:</b> {importResult.enrolledCount} enrolled · {importResult.createdCount} new
                    account{importResult.createdCount === 1 ? '' : 's'} created · {importResult.alreadyEnrolledCount}{' '}
                    already enrolled
                  </div>
                  {importResult.errors.length > 0 && (
                    <ul style={{ marginLeft: '16px', fontSize: '12px' }}>
                      {importResult.errors.map((err, i) => (
                        <li key={i}>{err}</li>
                      ))}
                    </ul>
                  )}
                </div>
              )}

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px' }}>
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={!csvFile || importing}
                >
                  {importing ? 'Importing…' : 'Import & Enroll'}
                </button>
              </div>
            </form>
          )}
        </div>

        <div className="mfoot">
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Done
          </button>
        </div>
      </div>
    </>,
    document.body,
  );
}
