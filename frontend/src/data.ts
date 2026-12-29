import { apiRequest, downloadCsv } from './api';
import { displayName, fmtAgo, initialsOf } from './components/SharedUI';
import { isDemo } from './dev/demo';
import * as demo from './dev/fixtures';
import type {
  AdminCourseSummary,
  AdminOverview,
  AssignmentDetail,
  AssignmentSummary,
  AssignmentUpsertPayload,
  FloatTolerancePreview,
  Course,
  CourseLeaderboardResponse,
  CourseMember,
  ImportMembersResult,
  ImportUsersResult,
  LeaderboardRow,
  NotificationItem,
  SubmissionDetail,
  SubmissionSummary,
  TestCase,
  User,
} from './types';

/**
 * Single data gateway for every view.
 *
 * Default: real Spring Boot API (unchanged).
 * `?demo=1` in a dev build: prototype sample data, so screens can be compared
 * 1:1 with docs/assets/HTML-StudentWorkflow/*.html.
 */
export const data = {
  demo: isDemo(),

  async courses(): Promise<Course[]> {
    if (isDemo()) return demo.demoCourses;
    return apiRequest<Course[]>('/courses');
  },

  async createCourse(input: {
    userId: number;
    code: string;
    courseName: string;
    description?: string;
  }): Promise<Course> {
    if (isDemo()) throw new Error('Creating courses requires the live backend.');
    return apiRequest<Course>('/courses', { method: 'POST', body: input });
  },

  async updateCourse(
    courseId: number,
    patch: { courseName?: string; description?: string },
  ): Promise<Course> {
    if (isDemo()) throw new Error('Updating courses requires the live backend.');
    return apiRequest<Course>(`/courses/${courseId}`, { method: 'PATCH', body: patch });
  },

  async deleteCourse(courseId: number): Promise<void> {
    if (isDemo()) throw new Error('Deleting courses requires the live backend.');
    await apiRequest(`/courses/${courseId}`, { method: 'DELETE' });
  },

  async enrollMember(courseId: number, userId: number): Promise<CourseMember[]> {
    if (isDemo()) throw new Error('Enrolling members requires the live backend.');
    return apiRequest<CourseMember[]>(`/courses/${courseId}/members`, {
      method: 'POST',
      body: { userId },
    });
  },

  async createStudent(username: string, password: string): Promise<User> {
    if (isDemo()) throw new Error('Creating students requires the live backend.');
    return apiRequest<User>('/users', {
      method: 'POST',
      body: { username, role: 'STUDENT', passwordHash: password },
    });
  },

  async importMembersCsv(
    courseId: number,
    file: File,
    defaultPassword?: string,
  ): Promise<ImportMembersResult> {
    if (isDemo()) throw new Error('CSV import requires the live backend.');
    const form = new FormData();
    form.append('file', file);
    if (defaultPassword && defaultPassword.trim()) {
      form.append('defaultPassword', defaultPassword.trim());
    }
    return apiRequest<ImportMembersResult>(`/courses/${courseId}/members/import`, {
      method: 'POST',
      body: form,
    });
  },

  async users(): Promise<User[]> {
    if (isDemo()) return [];
    return apiRequest<User[]>('/users');
  },

  async createUser(input: {
    username: string;
    role: User['role'];
    password: string;
  }): Promise<User> {
    if (isDemo()) throw new Error('Creating users requires the live backend.');
    return apiRequest<User>('/users', {
      method: 'POST',
      body: { username: input.username, role: input.role, passwordHash: input.password },
    });
  },

  async updateUser(
    userId: number,
    patch: { role?: User['role']; status?: 'ACTIVE' | 'LOCKED' | 'INACTIVE'; password?: string },
  ): Promise<User> {
    if (isDemo()) throw new Error('Updating users requires the live backend.');
    return apiRequest<User>(`/users/${userId}`, {
      method: 'PATCH',
      body: patch,
    });
  },

  async importUsersCsv(
    file: File,
    defaultPassword?: string,
    defaultRole?: User['role'],
  ): Promise<ImportUsersResult> {
    if (isDemo()) throw new Error('CSV import requires the live backend.');
    const form = new FormData();
    form.append('file', file);
    if (defaultPassword && defaultPassword.trim()) {
      form.append('defaultPassword', defaultPassword.trim());
    }
    if (defaultRole) {
      form.append('defaultRole', defaultRole);
    }
    return apiRequest<ImportUsersResult>('/users/import', {
      method: 'POST',
      body: form,
    });
  },

  async adminOverview(): Promise<AdminOverview> {
    return apiRequest<AdminOverview>('/admin/overview');
  },

  async adminCourses(): Promise<AdminCourseSummary[]> {
    return apiRequest<AdminCourseSummary[]>('/admin/courses');
  },

  async course(courseId: number): Promise<Course> {
    if (isDemo()) {
      return demo.demoCourses.find((c) => c.id === courseId) ?? demo.demoCourses[0];
    }
    return apiRequest<Course>(`/courses/${courseId}`);
  },

  async assignments(courseId: number): Promise<AssignmentSummary[]> {
    if (isDemo()) return demo.assignmentsForCourse(courseId);
    return apiRequest<AssignmentSummary[]>(`/courses/${courseId}/assignments`);
  },

  async assignment(assignmentId: number): Promise<AssignmentDetail> {
    if (isDemo()) return demo.demoAssignmentDetail(assignmentId);
    return apiRequest<AssignmentDetail>(`/assignments/${assignmentId}`);
  },

  async submissions(assignmentId: number): Promise<SubmissionSummary[]> {
    if (isDemo()) return demo.submissionsForAssignment(assignmentId);
    return apiRequest<SubmissionSummary[]>(`/assignments/${assignmentId}/submissions`);
  },

  async submission(submissionId: number): Promise<SubmissionDetail> {
    if (isDemo()) return demo.demoSubmissionDetail(submissionId);
    return apiRequest<SubmissionDetail>(`/submissions/${submissionId}`);
  },

  async createSubmission(
    assignmentId: number,
    sourceCode: string,
    programmingLanguage: string,
  ): Promise<SubmissionSummary> {
    if (isDemo()) return demo.demoCreateSubmission(assignmentId, sourceCode, programmingLanguage);
    return apiRequest<SubmissionSummary>(`/assignments/${assignmentId}/submissions`, {
      method: 'POST',
      body: { sourceCode, programmingLanguage },
    });
  },

  /* ---------------------------------------------------------------------
   * Lecturer ("teaching") gateway.
   * `submissions()` above already returns every student's rows for a
   * lecturer because the backend decides scope from the JWT; in demo mode
   * the fixtures provide a multi-student queue instead.
   * ------------------------------------------------------------------- */

  async assignmentSubmissions(assignmentId: number): Promise<SubmissionSummary[]> {
    if (isDemo()) return demo.demoReviewQueueFor(assignmentId);
    return apiRequest<SubmissionSummary[]>(`/assignments/${assignmentId}/submissions`);
  },

  async testRuns(assignmentId: number): Promise<SubmissionSummary[]> {
    if (isDemo()) return [];
    return apiRequest<SubmissionSummary[]>(`/assignments/${assignmentId}/test-runs`);
  },

  async createTestRun(
    assignmentId: number,
    sourceCode: string,
    programmingLanguage: string,
  ): Promise<SubmissionSummary> {
    if (isDemo()) throw new Error('Test run preview requires the live backend.');
    return apiRequest<SubmissionSummary>(`/assignments/${assignmentId}/test-runs`, {
      method: 'POST',
      body: { sourceCode, programmingLanguage },
    });
  },

  async members(courseId: number): Promise<CourseMember[]> {
    if (isDemo()) return demo.demoMembers;
    return apiRequest<CourseMember[]>(`/courses/${courseId}/members`);
  },

  async tests(assignmentId: number): Promise<TestCase[]> {
    if (isDemo()) return demo.demoTestsFor(assignmentId);
    return apiRequest<TestCase[]>(`/assignments/${assignmentId}/tests`);
  },

  async createTest(assignmentId: number, body: Partial<TestCase>): Promise<TestCase> {
    if (isDemo()) return demo.demoCreateTest(assignmentId, body);
    return apiRequest<TestCase>(`/assignments/${assignmentId}/tests`, { method: 'POST', body });
  },

  async updateTest(assignmentId: number, testId: number, body: Partial<TestCase>): Promise<TestCase> {
    if (isDemo()) return demo.demoUpdateTest(assignmentId, testId, body);
    return apiRequest<TestCase>(`/assignments/${assignmentId}/tests/${testId}`, { method: 'PATCH', body });
  },

  async deleteTest(assignmentId: number, testId: number): Promise<void> {
    if (isDemo()) return demo.demoDeleteTest(assignmentId, testId);
    await apiRequest(`/assignments/${assignmentId}/tests/${testId}`, { method: 'DELETE' });
  },

  async createAssignment(courseId: number, body: AssignmentUpsertPayload): Promise<AssignmentSummary> {
    if (isDemo()) return demo.demoCreateAssignment(courseId, body);
    return apiRequest<AssignmentSummary>(`/courses/${courseId}/assignments`, { method: 'POST', body });
  },

  async updateAssignment(assignmentId: number, body: AssignmentUpsertPayload): Promise<AssignmentSummary> {
    if (isDemo()) return demo.demoUpdateAssignment(assignmentId, body);
    return apiRequest<AssignmentSummary>(`/assignments/${assignmentId}`, { method: 'PATCH', body });
  },

  async deleteAssignment(assignmentId: number): Promise<void> {
    if (isDemo()) return demo.demoDeleteAssignment(assignmentId);
    await apiRequest(`/assignments/${assignmentId}`, { method: 'DELETE' });
  },

  async previewFloatTolerance(
    expected: number,
    absEps?: number | null,
    relEps?: number | null,
  ): Promise<FloatTolerancePreview> {
    if (isDemo()) {
      const a = absEps ?? 1e-4;
      const r = relEps ?? 1e-4;
      const tol = Math.max(a, r * Math.abs(expected));
      return { expected, min: expected - tol, max: expected + tol, effectiveTolerance: tol };
    }
    const params = new URLSearchParams({ expected: String(expected) });
    if (absEps !== null && absEps !== undefined) params.set('absEps', String(absEps));
    if (relEps !== null && relEps !== undefined) params.set('relEps', String(relEps));
    return apiRequest<FloatTolerancePreview>(`/assignments/float-tolerance/preview?${params.toString()}`);
  },

  async leaderboard(
    courseId?: number,
    currentUsername?: string,
    assignmentId?: number | null,
  ): Promise<LeaderboardRow[]> {
    if (isDemo()) return demo.demoLeaderboard;
    if (!courseId) return [];
    const qs = assignmentId != null ? `?assignmentId=${assignmentId}` : '';
    const res = await apiRequest<CourseLeaderboardResponse>(`/courses/${courseId}/leaderboard${qs}`);
    return res.entries.map((entry) => {
      const name = displayName(entry.username);
      return {
        rank: entry.rank,
        username: entry.username,
        name,
        initials: initialsOf(name),
        score: entry.bestScore,
        testsPassed: entry.testsPassed,
        testsTotal: entry.totalTests,
        assignmentsSolved: entry.assignmentsSolved,
        totalAssignments: entry.totalAssignments,
        attempts: entry.attempts,
        lastActive: fmtAgo(entry.lastActiveAt),
        you: Boolean(currentUsername && entry.username === currentUsername),
      };
    });
  },

  async exportCourseResultsCsv(courseId: number, courseCode?: string): Promise<string> {
    if (isDemo()) throw new Error('CSV export requires the live backend.');
    const fallback = `${courseCode || `course_${courseId}`}_results.csv`;
    return downloadCsv(`/courses/${courseId}/results/export`, fallback);
  },

  async exportAssignmentResultsCsv(assignmentId: number, code?: string): Promise<string> {
    if (isDemo()) throw new Error('CSV export requires the live backend.');
    const fallback = `${code || `assignment_${assignmentId}`}_results.csv`;
    return downloadCsv(`/assignments/${assignmentId}/results/export`, fallback);
  },

  async notifications(): Promise<NotificationItem[]> {
    if (isDemo()) return demo.demoNotifications;

    try {
      const courses = await apiRequest<Course[]>('/courses');
      const lists = await Promise.all(
        courses.map((c) =>
          apiRequest<AssignmentSummary[]>(`/courses/${c.id}/assignments`).catch(() => []),
        ),
      );
      const open = lists.flat().filter((a) => a.assignmentStatus === 'PUBLISHED');
      return open.slice(0, 4).map((a) => {
        const closes = a.closingTime
          ? new Date(a.closingTime).toLocaleString(undefined, {
              weekday: 'short',
              day: 'numeric',
              month: 'short',
              hour: '2-digit',
              minute: '2-digit',
            })
          : 'no deadline';
        return {
          text: `${a.code}: ${a.title} closes ${closes}`,
          when: 'open now',
          tone: 'amber' as const,
        };
      });
    } catch {
      return [];
    }
  },
};
