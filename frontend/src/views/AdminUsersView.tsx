import React, { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { Avatar, Empty, Search, displayName } from '../components/SharedUI';
import { useAuth } from '../state/auth';
import { useSetCrumb } from '../state/crumb';
import { useToast } from '../components/Toasts';
import { data } from '../data';
import type { ImportUsersResult, User } from '../types';

interface CsvUserPreviewRow {
  username: string;
  hasPassword: boolean;
  role: string;
}

function parseUsersCsvPreview(text: string): CsvUserPreviewRow[] {
  const lines = text.replace(/^\uFEFF/, '').split(/\r?\n/);
  const rows: CsvUserPreviewRow[] = [];
  let checkedHeader = false;
  for (const raw of lines) {
    if (!raw.trim()) continue;
    const parts = raw.split(',');
    const strip = (s: string) => s.trim().replace(/^"(.*)"$/, '$1').replace(/""/g, '"').trim();
    const username = strip(parts[0] ?? '');
    const password = strip(parts[1] ?? '');
    const role = strip(parts[2] ?? '').toUpperCase();
    if (!checkedHeader) {
      checkedHeader = true;
      const lower = username.toLowerCase();
      if (lower === 'username' || lower === 'user' || lower === 'student_id') continue;
    }
    if (username) {
      rows.push({ username, hasPassword: password.length > 0, role });
    }
  }
  return rows;
}

function downloadSampleUsersCsv() {
  const sample =
    'username,password,role\r\nalice.student,Pass123!,STUDENT\r\nbob.student,,STUDENT\r\ndr.hung,Teach123!,LECTURER\r\n';
  const blob = new Blob([sample], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'users_import_sample.csv';
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function AdminUsersView() {
  const { session } = useAuth();
  const { push } = useToast();
  const [users, setUsers] = useState<User[]>([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [busyId, setBusyId] = useState<number | null>(null);

  // Add / Edit modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<User | null>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<User['role']>('STUDENT');
  const [status, setStatus] = useState<'ACTIVE' | 'LOCKED'>('ACTIVE');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');

  // Import CSV modal state
  const [importOpen, setImportOpen] = useState(false);
  const [csvFile, setCsvFile] = useState<File | null>(null);
  const [csvPreview, setCsvPreview] = useState<CsvUserPreviewRow[]>([]);
  const [defaultRole, setDefaultRole] = useState<User['role']>('STUDENT');
  const [defaultPassword, setDefaultPassword] = useState('student123');
  const [importing, setImporting] = useState(false);
  const [importResult, setImportResult] = useState<ImportUsersResult | null>(null);

  useSetCrumb(['Admin'], 'Users');

  async function load() {
    setLoading(true);
    try {
      const list = await data.users();
      setUsers(list);
    } catch (err: any) {
      push(err?.message || 'Could not load users.', 'err');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return users
      .filter((u) => {
        const matchesQ = !q || `${displayName(u.username)} ${u.username}`.toLowerCase().includes(q);
        const matchesRole = !roleFilter || u.role === roleFilter;
        const uStatus = u.status ?? 'ACTIVE';
        const matchesStatus = !statusFilter || uStatus === statusFilter;
        return matchesQ && matchesRole && matchesStatus;
      })
      .sort((a, b) => a.id - b.id);
  }, [users, query, roleFilter, statusFilter]);

  function openAddModal() {
    setEditing(null);
    setUsername('');
    setPassword('');
    setRole('STUDENT');
    setStatus('ACTIVE');
    setFormError('');
    setModalOpen(true);
  }

  function openEditModal(u: User) {
    setEditing(u);
    setUsername(u.username);
    setPassword('');
    setRole(u.role);
    setStatus(u.status === 'LOCKED' ? 'LOCKED' : 'ACTIVE');
    setFormError('');
    setModalOpen(true);
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (saving) return;
    setFormError('');
    if (!editing) {
      if (!username.trim() || !password.trim()) {
        setFormError('Username and password are required.');
        return;
      }
      setSaving(true);
      try {
        const created = await data.createUser({
          username: username.trim(),
          role,
          password: password.trim(),
        });
        setUsers((prev) => [...prev, created]);
        push(`User @${created.username} created.`, 'ok');
        setModalOpen(false);
      } catch (err: any) {
        setFormError(err?.message || 'Could not create user.');
      } finally {
        setSaving(false);
      }
      return;
    }

    setSaving(true);
    try {
      const updated = await data.updateUser(editing.id, {
        role,
        status,
        password: password.trim() || undefined,
      });
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      push(`Updated @${updated.username}.`, 'ok');
      setModalOpen(false);
    } catch (err: any) {
      setFormError(err?.message || 'Could not update user.');
    } finally {
      setSaving(false);
    }
  }

  async function handleToggleLock(u: User) {
    if (busyId !== null) return;
    const nextStatus = u.status === 'LOCKED' ? 'ACTIVE' : 'LOCKED';
    setBusyId(u.id);
    try {
      const updated = await data.updateUser(u.id, { status: nextStatus });
      setUsers((prev) => prev.map((row) => (row.id === updated.id ? updated : row)));
      push(
        nextStatus === 'LOCKED' ? `Locked @${updated.username}.` : `Unlocked @${updated.username}.`,
        'ok',
      );
    } catch (err: any) {
      push(err?.message || 'Could not update status.', 'err');
    } finally {
      setBusyId(null);
    }
  }

  function openImportModal() {
    setCsvFile(null);
    setCsvPreview([]);
    setDefaultRole('STUDENT');
    setDefaultPassword('student123');
    setImportResult(null);
    setImportOpen(true);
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
      setCsvPreview(parseUsersCsvPreview(text));
    } catch {
      setCsvPreview([]);
    }
  }

  async function handleImportCsv(e: React.FormEvent) {
    e.preventDefault();
    if (!csvFile || importing) return;
    setImporting(true);
    try {
      const res = await data.importUsersCsv(csvFile, defaultPassword, defaultRole);
      setImportResult(res);
      push(
        `Imported CSV: ${res.createdCount} created · ${res.skippedCount} skipped.`,
        res.errors.length > 0 ? 'info' : 'ok',
      );
      if (res.createdCount > 0) {
        const refreshed = await data.users();
        setUsers(refreshed);
      }
    } catch (err: any) {
      push(err?.message || 'CSV import failed.', 'err');
    } finally {
      setImporting(false);
    }
  }

  if (loading) {
    return (
      <section className="screen on" id="scr-users">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Loading accounts…
        </div>
      </section>
    );
  }

  return (
    <section className="screen on" id="scr-users">
      <span className="kicker">administration · {users.length} accounts</span>
      <div style={{ display: 'flex', alignItems: 'center', gap: '14px', flexWrap: 'wrap' }}>
        <h1 className="pagetitle" style={{ margin: '6px 0 16px' }}>
          Users
        </h1>
        <span className="spacer" style={{ marginLeft: 'auto' }} />
        <button className="btn btn-sec" onClick={openImportModal}>
          Import CSV
        </button>
        <button className="btn btn-primary" onClick={openAddModal}>
          + Add user
        </button>
      </div>

      <div className="toolbar">
        <div className="searchbox" style={{ width: '250px' }}>
          <Search />
          <input
            placeholder="Search name or username…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
        <select className="mini" value={roleFilter} onChange={(e) => setRoleFilter(e.target.value)}>
          <option value="">All roles</option>
          <option value="STUDENT">STUDENT</option>
          <option value="LECTURER">LECTURER</option>
          <option value="ADMIN">ADMIN</option>
        </select>
        <select className="mini" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="">All statuses</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="LOCKED">LOCKED</option>
        </select>
        <span className="spacer" />
        <span className="mono dim small">{filtered.length} shown</span>
      </div>

      <div className="card">
        <table className="tbl hoverable">
          <thead>
            <tr>
              <th>User</th>
              <th>Role</th>
              <th>Status</th>
              <th className="num">Courses</th>
              <th className="num">Actions</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={5}>
                  <Empty icon={<Search size={16} />} padding={32}>
                    No users match your filters.
                  </Empty>
                </td>
              </tr>
            ) : (
              filtered.map((u) => {
                const isSelf = session?.userId === u.id;
                const locked = u.status === 'LOCKED';
                return (
                  <tr key={u.id}>
                    <td>
                      <span style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                        <Avatar
                          name={displayName(u.username)}
                          size={30}
                          radius={8}
                          role={u.role === 'ADMIN' ? 'admin' : u.role === 'LECTURER' ? 'lecturer' : 'student'}
                        />
                        <span>
                          <b>{displayName(u.username)}</b>
                          {isSelf && <span className="dim small"> (you)</span>}
                          <div className="mono dim small">@{u.username}</div>
                        </span>
                      </span>
                    </td>
                    <td>
                      <span className={`pill role-${u.role.toLowerCase()}`}>
                        <span className="dot" />
                        {u.role.toLowerCase()}
                      </span>
                    </td>
                    <td>
                      <span className={`pill ${locked ? 'st-err' : 'st-ok'}`}>
                        <span className="dot" />
                        {(u.status ?? 'ACTIVE').toLowerCase()}
                      </span>
                    </td>
                    <td className="num mono">{u.courseCount ?? 0}</td>
                    <td className="num">
                      <span className="rowactions">
                        <button className="btn btn-ghost btn-sm" onClick={() => openEditModal(u)}>
                          Edit
                        </button>
                        <button
                          className={`btn btn-sm ${locked ? 'btn-sec' : 'btn-ghost'}`}
                          disabled={isSelf || busyId === u.id}
                          title={isSelf ? 'Cannot lock your own account' : locked ? 'Unlock account' : 'Lock account'}
                          onClick={() => handleToggleLock(u)}
                        >
                          {busyId === u.id ? '…' : locked ? 'Unlock' : 'Lock'}
                        </button>
                      </span>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {modalOpen &&
        createPortal(
          <>
            <div className="overlay on" onClick={() => setModalOpen(false)} />
            <div className="modal on" role="dialog" aria-modal="true" aria-labelledby="user-modal-title">
              <form onSubmit={handleSave}>
                <div className="mhead">
                  <h3 id="user-modal-title">{editing ? `Edit @${editing.username}` : 'Add user'}</h3>
                  <button type="button" className="iconbtn" aria-label="Close" onClick={() => setModalOpen(false)}>
                    ✕
                  </button>
                </div>
                <div className="mbody">
                  {formError && (
                    <div className="notice red" style={{ marginBottom: '12px' }}>
                      <span>{formError}</span>
                    </div>
                  )}
                  <div className="field">
                    <label htmlFor="um-user">Username</label>
                    <input
                      id="um-user"
                      type="text"
                      value={username}
                      onChange={(e) => setUsername(e.target.value)}
                      disabled={Boolean(editing)}
                      placeholder="e.g. firstname.lastname"
                      required
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="um-pass">
                      {editing ? 'Reset password (leave blank to keep current)' : 'Password'}
                    </label>
                    <input
                      id="um-pass"
                      type="password"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder={editing ? 'Optional new password' : 'Initial password'}
                      required={!editing}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="um-role">Role</label>
                    <select
                      id="um-role"
                      value={role}
                      onChange={(e) => setRole(e.target.value as User['role'])}
                      disabled={Boolean(editing && session?.userId === editing.id)}
                    >
                      <option value="STUDENT">STUDENT</option>
                      <option value="LECTURER">LECTURER</option>
                      <option value="ADMIN">ADMIN</option>
                    </select>
                  </div>
                  {editing && (
                    <div className="field" style={{ marginBottom: 0 }}>
                      <label htmlFor="um-status">Status</label>
                      <select
                        id="um-status"
                        value={status}
                        onChange={(e) => setStatus(e.target.value as 'ACTIVE' | 'LOCKED')}
                        disabled={session?.userId === editing.id}
                      >
                        <option value="ACTIVE">ACTIVE</option>
                        <option value="LOCKED">LOCKED</option>
                      </select>
                    </div>
                  )}
                </div>
                <div className="mfoot">
                  <button type="button" className="btn btn-ghost" onClick={() => setModalOpen(false)} disabled={saving}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={saving}>
                    {saving ? 'Saving…' : editing ? 'Save changes' : 'Create user'}
                  </button>
                </div>
              </form>
            </div>
          </>,
          document.body,
        )}

      {importOpen &&
        createPortal(
          <>
            <div className="overlay on" onClick={() => setImportOpen(false)} />
            <div
              className="modal on"
              role="dialog"
              aria-modal="true"
              aria-labelledby="import-users-modal-title"
              style={{ width: 'min(540px, 94vw)' }}
            >
              <form onSubmit={handleImportCsv}>
                <div className="mhead">
                  <h3 id="import-users-modal-title">Import users from CSV</h3>
                  <button
                    type="button"
                    className="iconbtn"
                    aria-label="Close"
                    onClick={() => setImportOpen(false)}
                  >
                    ✕
                  </button>
                </div>
                <div className="mbody">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '12px' }}>
                    <span className="mut small">
                      Upload <code>username</code>, <code>username,password</code>, or{' '}
                      <code>username,password,role</code>.
                    </span>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      style={{ marginLeft: 'auto', flexShrink: 0 }}
                      onClick={downloadSampleUsersCsv}
                    >
                      Download sample CSV
                    </button>
                  </div>

                  <div className="field">
                    <label htmlFor="admin-csv-file">Users CSV file</label>
                    <input
                      id="admin-csv-file"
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

                  <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px' }}>
                    <div className="field">
                      <label htmlFor="admin-csv-role">Default role</label>
                      <select
                        id="admin-csv-role"
                        value={defaultRole}
                        onChange={(e) => setDefaultRole(e.target.value as User['role'])}
                      >
                        <option value="STUDENT">STUDENT</option>
                        <option value="LECTURER">LECTURER</option>
                        <option value="ADMIN">ADMIN</option>
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="admin-csv-pw">Default password</label>
                      <input
                        id="admin-csv-pw"
                        type="text"
                        value={defaultPassword}
                        onChange={(e) => setDefaultPassword(e.target.value)}
                        placeholder="student123"
                      />
                    </div>
                  </div>
                  <div className="hint" style={{ marginTop: '-8px', marginBottom: '12px' }}>
                    Used when a row leaves role or password blank. Existing usernames are skipped unchanged.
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
                            · {r.role || defaultRole} · {r.hasPassword ? 'custom password' : 'default password'}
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
                      style={{ marginBottom: '4px', flexDirection: 'column', gap: '6px' }}
                    >
                      <div>
                        <b>Import complete:</b> Created {importResult.createdCount} · Skipped{' '}
                        {importResult.skippedCount}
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
                </div>
                <div className="mfoot">
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() => setImportOpen(false)}
                    disabled={importing}
                  >
                    {importResult ? 'Done' : 'Cancel'}
                  </button>
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={!csvFile || importing}
                  >
                    {importing ? 'Importing…' : 'Import users'}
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
