import { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Avatar, Empty, Search } from './SharedUI';
import { data } from '../data';
import type { AssignmentSummary, LeaderboardRow } from '../types';

const TREND: Record<string, { cls: string; text: string }> = {
  up: { cls: 'up', text: '▲1' },
  down: { cls: 'down', text: '▼1' },
  same: { cls: 'same', text: '·' },
};

export interface LeaderboardPanelProps {
  courseId: number;
  assignments: AssignmentSummary[];
  currentUsername?: string;
  onExportCsv?: (assignmentId: number | null) => void;
  exportingCsv?: boolean;
  onRowsLoaded?: (rows: LeaderboardRow[]) => void;
}

export function LeaderboardPanel({
  courseId,
  assignments,
  currentUsername,
  onExportCsv,
  exportingCsv = false,
  onRowsLoaded,
}: LeaderboardPanelProps) {
  const [board, setBoard] = useState<LeaderboardRow[]>([]);
  const [boardLoading, setBoardLoading] = useState(false);
  const [boardQuery, setBoardQuery] = useState('');
  const [boardAssignmentId, setBoardAssignmentId] = useState<number | null>(null);

  useEffect(() => {
    setBoardAssignmentId(null);
    setBoardQuery('');
  }, [courseId]);

  useEffect(() => {
    let alive = true;
    setBoardLoading(true);
    data
      .leaderboard(courseId, currentUsername, boardAssignmentId)
      .then((rows) => {
        if (!alive) return;
        setBoard(rows);
        onRowsLoaded?.(rows);
      })
      .catch(() => {
        if (!alive) return;
        setBoard([]);
        onRowsLoaded?.([]);
      })
      .finally(() => {
        if (alive) setBoardLoading(false);
      });
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [courseId, currentUsername, boardAssignmentId]);

  const nonDraftAssignments = useMemo(
    () => assignments.filter((a) => a.assignmentStatus !== 'DRAFT'),
    [assignments],
  );

  const selectedAssignment = useMemo(
    () => nonDraftAssignments.find((a) => a.id === boardAssignmentId) ?? null,
    [nonDraftAssignments, boardAssignmentId],
  );

  const filteredBoard = useMemo(() => {
    const q = boardQuery.trim().toLowerCase();
    if (!q) return board;
    return board.filter((row) => `${row.name} ${row.username}`.toLowerCase().includes(q));
  }, [board, boardQuery]);

  return (
    <>
      <div className="toolbar">
        <div style={{ display: 'flex', alignItems: 'center', gap: '9px' }}>
          <span className="livedot" />
          <b style={{ fontFamily: 'var(--disp)', fontSize: '15px' }}>Live leaderboard</b>
          <span className="dim small">
            {boardLoading
              ? 'loading…'
              : selectedAssignment
                ? `filtered to ${selectedAssignment.code}`
                : 'updates as submissions are judged'}
          </span>
        </div>
        <span className="spacer" />
        <select
          className="mini"
          aria-label="Filter leaderboard by assignment"
          value={boardAssignmentId ?? ''}
          onChange={(e) => setBoardAssignmentId(e.target.value ? Number(e.target.value) : null)}
        >
          <option value="">All assignments</option>
          {nonDraftAssignments.map((a) => (
            <option key={a.id} value={a.id}>
              {a.code} — {a.title}
            </option>
          ))}
        </select>
        <div className="searchbox" style={{ width: '230px' }}>
          <Search />
          <input
            id="lb-q"
            placeholder="Search student…"
            value={boardQuery}
            onChange={(e) => setBoardQuery(e.target.value)}
          />
        </div>
        {onExportCsv && (
          <button
            className="btn btn-sec btn-sm"
            disabled={exportingCsv}
            onClick={() => onExportCsv(boardAssignmentId)}
          >
            {exportingCsv
              ? 'Exporting…'
              : selectedAssignment
                ? `Export ${selectedAssignment.code} CSV`
                : 'Export Course CSV'}
          </button>
        )}
      </div>

      {board.length >= 3 && (
        <div className="podiumrow">
          {[board[1], board[0], board[2]].map((row) => (
            <div key={row.username} className={`podium p${row.rank} ${row.you ? 'you' : ''}`}>
              <div className="prank">{row.rank}</div>
              <Avatar name={row.name} size={52} radius={14} />
              <div className="pname">{row.name}</div>
              <div className="puser">{row.username}</div>
              <div className="pscore">{row.score.toFixed(1)}</div>
              <div className="pmeta">
                <span>
                  {row.trend ? (
                    <span className={`trend ${TREND[row.trend].cls}`}>{TREND[row.trend].text}</span>
                  ) : (
                    `${row.attempts ?? 0} attempts`
                  )}
                </span>
                <span>
                  {row.testsPassed ?? '—'}/{row.testsTotal ?? '—'} tests
                </span>
                <span>{row.lastActive ?? '—'}</span>
              </div>
            </div>
          ))}
        </div>
      )}

      <div className="card">
        <table className="tbl hoverable">
          <thead>
            <tr>
              <th style={{ width: '52px' }}>Rank</th>
              <th>Student</th>
              <th className="num">Tests passed</th>
              <th className="num">Attempts</th>
              <th>Last active</th>
              <th className="num">Best score</th>
            </tr>
          </thead>
          <tbody id="lb-rows">
            {filteredBoard.length === 0 ? (
              <tr>
                <td colSpan={6}>
                  <Empty icon={<Search size={15} />}>
                    {board.length === 0
                      ? 'No enrolled students in this course yet.'
                      : 'No students match your search.'}
                  </Empty>
                </td>
              </tr>
            ) : (
              filteredBoard.map((row) => (
                <tr
                  key={`${row.rank}-${row.username}`}
                  className={
                    [row.you ? 'lb-you' : '', row.rank === 1 ? 'lb-top1' : '']
                      .filter(Boolean)
                      .join(' ') || undefined
                  }
                >
                  <td>
                    <span
                      className="dispnum"
                      style={{
                        fontSize: '16px',
                        color: row.you ? 'var(--accent-text)' : row.rank <= 3 ? 'var(--ink)' : 'var(--dim)',
                      }}
                    >
                      {row.rank}
                    </span>
                  </td>
                  <td>
                    <span style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                      <Avatar name={row.name} size={28} radius={8} />
                      <span>
                        <b>{row.name}</b>
                        {row.you && <span className="dim small"> (you)</span>}
                        <div className="mono dim small">{row.username}</div>
                      </span>
                    </span>
                  </td>
                  <td className="num mono">
                    {row.testsPassed ?? '—'}/{row.testsTotal ?? '—'}
                  </td>
                  <td className="num mono dim">{row.attempts ?? '—'}</td>
                  <td className="mut small">{row.lastActive ?? '—'}</td>
                  <td className="num">
                    <span className="lb-scorecell">{row.score.toFixed(1)}</span>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      <p className="dim small" style={{ marginTop: '12px', display: 'flex', alignItems: 'center', gap: '6px' }}>
        <ArrowRight size={15} />{' '}
        {selectedAssignment
          ? `Best score per student for ${selectedAssignment.code}. Ties break by earlier achievement, then fewest attempts.`
          : 'Best score per student, across closed and published assignments. Ties break by earlier achievement, then fewest attempts.'}
      </p>
    </>
  );
}
