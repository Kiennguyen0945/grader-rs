import React, { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { Avatar, Empty, Search, displayName } from '../components/SharedUI';
import { useAuth } from '../state/auth';
import { useSetCrumb } from '../state/crumb';
import { useToast } from '../components/Toasts';
import { data } from '../data';
import type { User } from '../types';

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
    </section>
  );
}
