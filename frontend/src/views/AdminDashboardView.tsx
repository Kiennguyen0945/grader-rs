import { useEffect, useState } from 'react';
import {
  Book,
  Empty,
  GradeCell,
  SubPill,
  Terminal,
  displayName,
  fmtAgo,
} from '../components/SharedUI';
import { useAuth } from '../state/auth';
import { useSetCrumb } from '../state/crumb';
import { data } from '../data';
import { navigate } from '../router';
import type { AdminOverview } from '../types';

function greeting(now = new Date()) {
  const h = now.getHours();
  if (h < 12) return 'Good morning';
  if (h < 18) return 'Good afternoon';
  return 'Good evening';
}

const UsersBadgeIcon = () => (
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
    <circle cx="9" cy="8" r="3.5" />
    <path d="M2.5 20a6.5 6.5 0 0 1 13 0" />
    <circle cx="17" cy="9" r="2.5" />
    <path d="M16.5 14.5A5 5 0 0 1 21.5 20" />
  </svg>
);

export function AdminDashboardView() {
  const { session } = useAuth();
  const [overview, setOverview] = useState<AdminOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  useSetCrumb(['Admin'], 'Dashboard');

  async function load(initial = false) {
    if (initial) setLoading(true);
    else setRefreshing(true);
    try {
      const res = await data.adminOverview();
      setOverview(res);
      setError('');
    } catch (err: any) {
      setError(err?.message || 'Could not load admin overview.');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }

  useEffect(() => {
    load(true);
    const id = window.setInterval(() => load(false), 5000);
    return () => window.clearInterval(id);
  }, []);

  const firstName = displayName(session?.username ?? 'admin').split(' ')[0] || 'Admin';

  if (loading && !overview) {
    return (
      <section className="screen on" id="scr-dashboard">
        <div style={{ padding: '60px', textAlign: 'center' }} className="mut">
          <span className="spin" /> Loading administration overview…
        </div>
      </section>
    );
  }

  const allHealthy = Boolean(overview?.databaseUp && overview?.rabbitMqUp);

  return (
    <section className="screen on" id="scr-dashboard">
      <span className="kicker">administration</span>
      <div style={{ display: 'flex', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }}>
        <h1 className="pagetitle" style={{ margin: '6px 0 2px' }}>
          {greeting()}, {firstName}.
        </h1>
        <span className="spacer" style={{ marginLeft: 'auto' }} />
        <button className="btn btn-sec btn-sm" onClick={() => load(false)} disabled={refreshing}>
          {refreshing ? 'Refreshing…' : 'Refresh'}
        </button>
      </div>
      <p className="mut" style={{ marginBottom: '4px' }}>
        <span
          className={allHealthy ? 'livedot' : undefined}
          style={
            allHealthy
              ? { marginRight: '6px' }
              : {
                  display: 'inline-block',
                  width: '7px',
                  height: '7px',
                  borderRadius: '50%',
                  background: 'var(--err)',
                  marginRight: '6px',
                }
          }
        />
        {allHealthy ? 'System healthy' : 'Degraded infrastructure'} · PostgreSQL{' '}
        <b style={{ color: overview?.databaseUp ? 'var(--ok)' : 'var(--err)' }}>
          {overview?.databaseUp ? 'UP' : 'DOWN'}
        </b>{' '}
        · RabbitMQ{' '}
        <b style={{ color: overview?.rabbitMqUp ? 'var(--ok)' : 'var(--err)' }}>
          {overview?.rabbitMqUp ? 'UP' : 'DOWN'}
        </b>{' '}
        · {overview?.queuedSubmissions ?? 0} queued / {overview?.runningSubmissions ?? 0} running
      </p>

      {error && (
        <div className="banner b-err" style={{ margin: '16px 0' }}>
          <div className="bic">
            <Terminal />
          </div>
          <div>
            <h3>COULD NOT LOAD</h3>
            <p>{error}</p>
          </div>
          <span className="spacer" style={{ marginLeft: 'auto' }} />
          <button className="btn btn-sec btn-sm" onClick={() => load(true)}>
            Retry
          </button>
        </div>
      )}

      <div className="stats six">
        <div className="stat">
          <div className="sv">{overview?.totalUsers ?? 0}</div>
          <div className="sl">Total users</div>
        </div>
        <div className="stat">
          <div className="sv" style={{ color: 'var(--ok)' }}>
            {overview?.activeUsers ?? 0}
          </div>
          <div className="sl">Active</div>
        </div>
        <div className="stat">
          <div className="sv" style={{ color: (overview?.lockedUsers ?? 0) > 0 ? 'var(--err)' : 'var(--dim)' }}>
            {overview?.lockedUsers ?? 0}
          </div>
          <div className="sl">Locked</div>
        </div>
        <div className="stat">
          <div className="sv">{overview?.totalCourses ?? 0}</div>
          <div className="sl">Courses</div>
        </div>
        <div className="stat">
          <div className="sv">{overview?.totalAssignments ?? 0}</div>
          <div className="sl">Assignments</div>
        </div>
        <div className="stat hot">
          <div className="sv">{overview?.totalSubmissions ?? 0}</div>
          <div className="sl">Submissions</div>
        </div>
      </div>

      <div className="grid2">
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' }}>
            <button
              className="card pad"
              style={{ textAlign: 'left', transition: '.18s', cursor: 'pointer' }}
              onClick={() => navigate('/admin/users')}
            >
              <div style={{ color: 'var(--accent-text)', marginBottom: '10px' }}>
                <UsersBadgeIcon />
              </div>
              <h2 className="cardtitle">Manage users</h2>
              <p className="mut small" style={{ marginTop: '5px' }}>
                Roles, accounts, lock &amp; unlock.
              </p>
            </button>
            <button
              className="card pad"
              style={{ textAlign: 'left', transition: '.18s', cursor: 'pointer' }}
              onClick={() => navigate('/admin/courses')}
            >
              <div style={{ color: 'var(--violet-hi)', marginBottom: '10px' }}>
                <Book size={20} />
              </div>
              <h2 className="cardtitle">Manage courses</h2>
              <p className="mut small" style={{ marginTop: '5px' }}>
                Create courses, assign lecturers &amp; enroll.
              </p>
            </button>
          </div>

          <div className="card">
            <div className="cardhead">
              <span className="livedot" />
              <h2 className="cardtitle">Grading queue &amp; health</h2>
              <span className="spacer" />
              <span className="pill st-queued">
                <span className="dot" />
                {overview?.queuedSubmissions ?? 0} queued
              </span>
              <span className="pill st-run">
                <span className="dot" />
                {overview?.runningSubmissions ?? 0} running
              </span>
              {(overview?.systemErrorSubmissions ?? 0) > 0 && (
                <span className="pill st-sys">
                  <span className="dot" />
                  {overview?.systemErrorSubmissions} sys err
                </span>
              )}
            </div>
            {!overview || overview.activeQueue.length === 0 ? (
              <Empty icon={<Terminal size={20} />} padding={28}>
                Grading queue is idle — no submissions waiting or running right now.
              </Empty>
            ) : (
              <table className="tbl hoverable">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Course · Assignment</th>
                    <th>Student</th>
                    <th>Status</th>
                    <th>Submitted</th>
                  </tr>
                </thead>
                <tbody>
                  {overview.activeQueue.map((item) => (
                    <tr
                      key={item.submissionId}
                      className="clickable"
                      onClick={() => navigate(`/teach/submissions/${item.submissionId}`)}
                    >
                      <td className="mono dim">#{item.submissionId}</td>
                      <td className="mono small">
                        {item.courseCode} · {item.assignmentCode}
                      </td>
                      <td>
                        <b>{displayName(item.username)}</b>{' '}
                        <span className="mono dim small">#{item.attemptNumber}</span>
                      </td>
                      <td>
                        <SubPill status={item.status} />
                      </td>
                      <td className="mut small">{fmtAgo(item.submittedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>

        <div className="card">
          <div className="cardhead">
            <h2 className="cardtitle">Recent submissions</h2>
            <span className="spacer" />
            <span className="mono dim small">{overview?.recentSubmissions.length ?? 0}</span>
          </div>
          {!overview || overview.recentSubmissions.length === 0 ? (
            <Empty icon={<Terminal size={20} />} padding={28}>
              No submissions recorded yet.
            </Empty>
          ) : (
            <table className="tbl hoverable">
              <thead>
                <tr>
                  <th>Student</th>
                  <th>Assignment</th>
                  <th>Status</th>
                  <th className="num">Grade</th>
                </tr>
              </thead>
              <tbody>
                {overview.recentSubmissions.slice(0, 8).map((item) => (
                  <tr
                    key={item.submissionId}
                    className="clickable"
                    onClick={() => navigate(`/teach/submissions/${item.submissionId}`)}
                  >
                    <td>
                      <b>{displayName(item.username)}</b>
                      <div className="mono dim small">{fmtAgo(item.submittedAt)}</div>
                    </td>
                    <td className="mono small">
                      <span className="dim">{item.courseCode}</span> · {item.assignmentCode}
                    </td>
                    <td>
                      <SubPill status={item.status} />
                    </td>
                    <td className="num">
                      <GradeCell grade={item.grade} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </section>
  );
}
