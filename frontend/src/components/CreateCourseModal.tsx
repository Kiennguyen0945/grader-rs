import React, { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { data } from '../data';
import { useAuth } from '../state/auth';
import { useToast } from './Toasts';
import type { Course } from '../types';

export interface CreateCourseModalProps {
  open: boolean;
  onClose: () => void;
  onCreated?: (course: Course) => void;
}

export function CreateCourseModal({ open, onClose, onCreated }: CreateCourseModalProps) {
  const { session } = useAuth();
  const { push } = useToast();
  const [code, setCode] = useState('');
  const [courseName, setCourseName] = useState('');
  const [description, setDescription] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!open) return;
    setCode('');
    setCourseName('');
    setDescription('');
    setError('');
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const trimmedCode = code.trim().toUpperCase();
    const trimmedName = courseName.trim();
    if (!trimmedCode || !trimmedName) {
      setError('Course code and course name are required.');
      return;
    }
    if (!session?.userId) {
      setError('Unable to determine your user ID. Please sign in again.');
      return;
    }

    setSaving(true);
    setError('');
    try {
      const created = await data.createCourse({
        userId: session.userId,
        code: trimmedCode,
        courseName: trimmedName,
        description: description.trim(),
      });
      push(`Course ${created.code} created.`, 'ok');
      onClose();
      onCreated?.(created);
    } catch (err: any) {
      setError(err?.message || 'Could not create course.');
    } finally {
      setSaving(false);
    }
  }

  return createPortal(
    <>
      <div className="overlay on" onClick={onClose} />
      <div className="modal on" role="dialog" aria-modal="true" aria-labelledby="create-course-title">
        <form onSubmit={handleSubmit}>
          <div className="mhead">
            <h3 id="create-course-title">Create new course</h3>
            <button type="button" className="iconbtn" aria-label="Close" onClick={onClose}>
              ✕
            </button>
          </div>
          <div className="mbody">
            {error && (
              <div className="notice red" style={{ marginBottom: '14px' }}>
                <span>{error}</span>
              </div>
            )}
            <div className="field">
              <label htmlFor="cc-code">Course code</label>
              <input
                id="cc-code"
                type="text"
                placeholder="e.g. CS301"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                autoFocus
                required
              />
            </div>
            <div className="field">
              <label htmlFor="cc-name">Course name</label>
              <input
                id="cc-name"
                type="text"
                placeholder="e.g. Operating Systems"
                value={courseName}
                onChange={(e) => setCourseName(e.target.value)}
                required
              />
            </div>
            <div className="field" style={{ marginBottom: 0 }}>
              <label htmlFor="cc-desc">Description</label>
              <textarea
                id="cc-desc"
                placeholder="Short overview of topics and lab format…"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>
          </div>
          <div className="mfoot">
            <button type="button" className="btn btn-ghost" onClick={onClose} disabled={saving}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={saving}>
              {saving ? 'Creating…' : 'Create course'}
            </button>
          </div>
        </form>
      </div>
    </>,
    document.body,
  );
}
