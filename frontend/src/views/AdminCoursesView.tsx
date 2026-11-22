import React, { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { Book, Empty, Search, displayName } from '../components/SharedUI';
import { useAuth } from '../state/auth';
import { useSetCrumb } from '../state/crumb';
import { useToast } from '../components/Toasts';
import { data } from '../data';
import { navigate } from '../router';
import type { AdminCourseSummary, User } from '../types';

export function AdminCoursesView() {
  const { session } = useAuth();
  const { push } = useToast();
  const [courses, setCourses] = useState<AdminCourseSummary[]>([]);
  const [lecturers, setLecturers] = useState<User[]>([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');

  // Create / Edit course modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<AdminCourseSummary | null>(null);
  const [code, setCode] = useState('');
  const [courseName, setCourseName] = useState('');
  const [description, setDescription] = useState('');
  const [ownerUserId, setOwnerUserId] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');

  useSetCrumb(['Admin'], 'Courses');

  async function load() {
    setLoading(true);
    try {
      const [list, allUsers] = await Promise.all([
        data.adminCourses(),
        data.users().catch(() => []),
      ]);
      setCourses(list);
      setLecturers(allUsers.filter((u) => u.role === 'LECTURER' || u.role === 'ADMIN'));
    } catch (err: any) {
      push(err?.message || 'Could not load courses.', 'err');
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
    if (!q) return courses;
    return courses.filter((c) =>
      `${c.code} ${c.courseName} ${c.description ?? ''} ${c.lecturers.join(' ')}`.toLowerCase().includes(q),
    );
  }, [courses, query]);

  function openCreateModal() {
    setEditing(null);
    setCode('');
    setCourseName('');
    setDescription('');
    const defaultLecturer = lecturers.find((u) => u.role === 'LECTURER') ?? lecturers[0];
    setOwnerUserId(String(defaultLecturer?.id ?? session?.userId ?? ''));
    setFormError('');
    setModalOpen(true);
  }

  function openEditModal(c: AdminCourseSummary) {
    setEditing(c);
    setCode(c.code);
    setCourseName(c.courseName);
    setDescription(c.description ?? '');
    setFormError('');
    setModalOpen(true);
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (saving) return;
    setFormError('');

    if (!editing) {
      const trimmedCode = code.trim().toUpperCase();
      const trimmedName = courseName.trim();
      const uid = Number(ownerUserId) || session?.userId;
      if (!trimmedCode || !trimmedName || !uid) {
        setFormError('Course code, course name, and lecturer are required.');
        return;
      }
      setSaving(true);
      try {
        await data.createCourse({
          userId: uid,
          code: trimmedCode,
          courseName: trimmedName,
          description: description.trim(),
        });
        push(`Course ${trimmedCode} created.`, 'ok');
        setModalOpen(false);
        await load();
      } catch (err: any) {
        setFormError(err?.message || 'Could not create course.');
      } finally {
        setSaving(false);
      }
      return;
    }

    setSaving(true);
    try {
      await data.updateCourse(editing.id, {
        courseName: courseName.trim(),
        description: description.trim(),
      });
      push(`Updated ${editing.code}.`, 'ok');
      setModalOpen(false);
      await load();
    } catch (err: any) {
      setFormError(err?.message || 'Could not update course.');
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete(c: AdminCourseSummary) {
    if (!window.confirm(`Delete ${c.code} (${c.courseName})? This cannot be undone.`)) return;
    try {
      await data.deleteCourse(c.id);
      setCourses((prev) => prev.filter((row) => row.id !== c.id));
      push(`Deleted ${c.code}.`, 'ok');
    } catch (err: any) {
      push(err?.message || 'Could not delete course.', 'err');
    }
  }

  if (loading) {
    return (
      <section className="screen on" id="scr-acourses">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Loading courses…
        </div>
      </section>
    );
  }

  return (
    <section className="screen on" id="scr-acourses">
      <span className="kicker">administration · {courses.length} courses</span>
      <div style={{ display: 'flex', alignItems: 'center', gap: '14px', flexWrap: 'wrap' }}>
        <h1 className="pagetitle" style={{ margin: '6px 0 16px' }}>
          Courses
        </h1>
        <span className="spacer" style={{ marginLeft: 'auto' }} />
        <button className="btn btn-primary" onClick={openCreateModal}>
          + Create course
        </button>
      </div>

      <div className="toolbar">
        <div className="searchbox" style={{ width: '270px' }}>
          <Search />
          <input
            placeholder="Search code, name, lecturer…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
      </div>

      <div className="card">
        <table className="tbl hoverable">
          <thead>
            <tr>
              <th>Code</th>
              <th>Course name</th>
              <th>Lecturer</th>
              <th className="num">Assignments</th>
              <th className="num">Students</th>
              <th className="num">Actions</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={6}>
                  <Empty icon={<Book size={20} />} padding={32}>
                    No courses found.
                  </Empty>
                </td>
              </tr>
            ) : (
              filtered.map((c) => (
                <tr key={c.id}>
                  <td>
                    <span className="chip">{c.code}</span>
                  </td>
                  <td>
                    <b>{c.courseName}</b>
                    {c.description && <div className="dim small">{c.description}</div>}
                  </td>
                  <td className="mut small">
                    {c.lecturers.length > 0 ? c.lecturers.map(displayName).join(', ') : '—'}
                  </td>
                  <td className="num mono">{c.assignmentCount}</td>
                  <td className="num mono">{c.studentCount}</td>
                  <td className="num">
                    <span className="rowactions">
                      <button
                        className="btn btn-ghost btn-sm"
                        onClick={() => navigate(`/admin/courses/${c.id}`)}
                      >
                        Open
                      </button>
                      <button
                        className="btn btn-ghost btn-sm"
                        onClick={() => navigate(`/admin/courses/${c.id}?tab=members`)}
                      >
                        Members
                      </button>
                      <button className="btn btn-ghost btn-sm" onClick={() => openEditModal(c)}>
                        Edit
                      </button>
                      <button className="btn btn-ghost btn-sm" onClick={() => handleDelete(c)}>
                        Delete
                      </button>
                    </span>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {modalOpen &&
        createPortal(
          <>
            <div className="overlay on" onClick={() => setModalOpen(false)} />
            <div className="modal on" role="dialog" aria-modal="true" aria-labelledby="ac-modal-title">
              <form onSubmit={handleSave}>
                <div className="mhead">
                  <h3 id="ac-modal-title">{editing ? `Edit ${editing.code}` : 'Create course'}</h3>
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
                    <label htmlFor="ac-code">Course code</label>
                    <input
                      id="ac-code"
                      type="text"
                      value={code}
                      onChange={(e) => setCode(e.target.value)}
                      disabled={Boolean(editing)}
                      placeholder="e.g. CS301"
                      required
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="ac-name">Course name</label>
                    <input
                      id="ac-name"
                      type="text"
                      value={courseName}
                      onChange={(e) => setCourseName(e.target.value)}
                      placeholder="e.g. Operating Systems"
                      required
                    />
                  </div>
                  {!editing && (
                    <div className="field">
                      <label htmlFor="ac-lecturer">Assign lecturer</label>
                      <select
                        id="ac-lecturer"
                        value={ownerUserId}
                        onChange={(e) => setOwnerUserId(e.target.value)}
                        required
                      >
                        {lecturers.map((u) => (
                          <option key={u.id} value={u.id}>
                            {displayName(u.username)} (@{u.username}) — {u.role}
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                  <div className="field" style={{ marginBottom: 0 }}>
                    <label htmlFor="ac-desc">Description</label>
                    <textarea
                      id="ac-desc"
                      value={description}
                      onChange={(e) => setDescription(e.target.value)}
                      placeholder="Short course overview…"
                    />
                  </div>
                </div>
                <div className="mfoot">
                  <button type="button" className="btn btn-ghost" onClick={() => setModalOpen(false)} disabled={saving}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={saving}>
                    {saving ? 'Saving…' : editing ? 'Save changes' : 'Create course'}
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
