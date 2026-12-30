/**
 * Shapes returned by the existing Spring Boot API.
 * Field names match the backend DTOs exactly (no backend changes involved).
 */

export type AssignmentStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED';

export type SubmissionStatus =
  | 'QUEUED'
  | 'RUNNING'
  | 'ACCEPTED'
  | 'WRONG_ANSWER'
  | 'COMPILE_ERROR'
  | 'TIME_LIMIT_EXCEEDED'
  | 'MEMORY_LIMIT_EXCEEDED'
  | 'RUNTIME_ERROR'
  | 'SYSTEM_ERROR'
  | 'NOT_RUN'
  | 'OUTPUT_LIMIT_EXCEEDED';

/** Per-test verdict from `submission_tests` — note `PASSED` instead of `ACCEPTED`. */
export type TestStatus = SubmissionStatus | 'PASSED';

export type ProgrammingLanguage = 'JAVA' | 'PYTHON' | string;

export type ComparisonMode =
  | 'NORMALIZED_LINES'
  | 'EXACT'
  | 'TOKEN_FLOAT'
  | 'UNORDERED_LINES';

/** `GET /api/courses` (Course entity). Only the flat fields are relied upon. */
export interface Course {
  id: number;
  code: string;
  courseName: string;
  description?: string | null;
  /** demo-mode only metadata (not exposed by the backend) */
  term?: string;
  students?: number;
  lecturer?: string;
}

/** `GET /api/courses/{courseId}/assignments` — AssignmentResponseDto */
export interface AssignmentSummary {
  id: number;
  courseId: number;
  userId?: number;
  code: string;
  title: string;
  assignmentStatus: AssignmentStatus;
  description?: string | null;
  submissionLimit?: number | null;
  openingTime?: string | null;
  closingTime?: string | null;
  allowedLanguages?: ProgrammingLanguage[];
  comparisonMode?: ComparisonMode;
  floatAbsEps?: number | null;
  floatRelEps?: number | null;
  starterCode?: string | null;
  driverCodePublic?: boolean;
  /** joined client-side from the course list */
  courseCode?: string;
  /** aggregates added by AssignmentResponseDto */
  testCount?: number;
  submissionCount?: number;
  /** demo-mode only */
  timeLimitMs?: number;
  memoryLimitKib?: number;
}

export interface SampleTestCase {
  id: number;
  name?: string | null;
  input?: string | null;
  expectedOutput: string;
  displayOrder: number;
}

/** `GET /api/assignments/{assignmentId}` — AssignmentDetailResponseDto */
export interface AssignmentDetail extends AssignmentSummary {
  /** populated for lecturers/admins only; null for students */
  driverCode?: string | null;
  sampleTestCases: SampleTestCase[];
}

export interface AssignmentUpsertPayload {
  userId?: number;
  code?: string;
  title?: string;
  assignmentStatus?: AssignmentStatus;
  description?: string | null;
  submissionLimit?: number | null;
  openingTime?: string | null;
  closingTime?: string | null;
  allowedLanguages?: ProgrammingLanguage[];
  comparisonMode?: ComparisonMode;
  floatAbsEps?: number | null;
  floatRelEps?: number | null;
  clearFloatAbsEps?: boolean;
  clearFloatRelEps?: boolean;
  starterCode?: string | null;
  driverCode?: string | null;
  driverCodePublic?: boolean;
}

/** `GET /api/assignments/float-tolerance/preview` — FloatToleranceHelper.AcceptedRange */
export interface FloatTolerancePreview {
  expected: number;
  min: number;
  max: number;
  effectiveTolerance: number;
}

/** `GET /api/assignments/{assignmentId}/submissions` — SubmissionResponseDto */
export interface SubmissionSummary {
  submissionId: number;
  assignmentId: number;
  userId: number;
  username?: string;
  sourceCode: string;
  programmingLanguage?: ProgrammingLanguage;
  status: SubmissionStatus;
  grade?: number | null;
  attemptNumber: number;
  isTestRun?: boolean;
  /** earliest grading run for this submission (backend derives it) */
  submittedAt?: string | null;
}

export interface SubmissionTestResult {
  testId: number;
  testName?: string | null;
  displayOrder: number;
  status: TestStatus;
  input?: string | null;
  expectedOutput: string;
  actualOutput?: string | null;
  executionTimeMs?: number | null;
  memoryUsedKib?: number | null;
  stderr?: string | null;
}

/** `GET /api/submissions/{submissionId}` — SubmissionDetailResponseDto */
export interface SubmissionDetail extends SubmissionSummary {
  passedTests: number;
  totalTests: number;
  errorString?: string | null;
  /** public tests only (safe for students) */
  sampleTestResults: SubmissionTestResult[];
  /** every test — populated for lecturers only */
  testResults?: SubmissionTestResult[];
}

/** `GET /api/assignments/{assignmentId}/tests` — TestResponseDto */
export interface TestCase {
  testId: number;
  name?: string | null;
  input?: string | null;
  expectedOutput: string;
  isPublic: boolean;
  displayOrder: number;
  timeLimitMs?: number | null;
  memoryLimitKib?: number | null;
}

export interface TestStats {
  total: number;
  publicCount: number;
  privateCount: number;
}

/** `POST /api/auth/login` */
export interface LoginResponse {
  accessToken: string;
}

/** `GET /api/users` — UserSummary */
export interface User {
  id: number;
  username: string;
  role: 'ADMIN' | 'LECTURER' | 'STUDENT';
  status?: 'ACTIVE' | 'INACTIVE' | 'LOCKED' | string;
  courseCount?: number;
}

export interface AdminSubmissionItem {
  submissionId: number;
  courseId: number;
  courseCode: string;
  assignmentId: number;
  assignmentCode: string;
  username: string;
  attemptNumber: number;
  status: SubmissionStatus;
  programmingLanguage?: ProgrammingLanguage | null;
  grade?: number | null;
  submittedAt?: string | null;
}

export interface AdminOverview {
  totalUsers: number;
  activeUsers: number;
  lockedUsers: number;
  totalCourses: number;
  totalAssignments: number;
  totalSubmissions: number;
  queuedSubmissions: number;
  runningSubmissions: number;
  systemErrorSubmissions: number;
  databaseUp: boolean;
  rabbitMqUp: boolean;
  activeQueue: AdminSubmissionItem[];
  recentSubmissions: AdminSubmissionItem[];
}

export interface AdminCourseSummary {
  id: number;
  code: string;
  courseName: string;
  description?: string | null;
  lecturers: string[];
  assignmentCount: number;
  memberCount: number;
  studentCount: number;
}

/** `GET /api/courses/{courseId}/members` — MemberResponseDto */
export interface CourseMember {
  id: number;
  username: string;
  role: User['role'];
}

/** `POST /api/courses/{courseId}/members/import` — ImportMembersResponseDto */
export interface ImportMembersResult {
  createdCount: number;
  enrolledCount: number;
  alreadyEnrolledCount: number;
  errors: string[];
  members: CourseMember[];
}

/** `POST /api/users/import` — ImportUsersResponseDto */
export interface ImportUsersResult {
  createdCount: number;
  skippedCount: number;
  errors: string[];
}

export interface CourseLeaderboardEntry {
  rank: number;
  userId: number;
  username: string;
  bestScore: number;
  testsPassed: number;
  totalTests: number;
  assignmentsSolved: number;
  totalAssignments: number;
  attempts: number;
  achievedAt: string | null;
  lastActiveAt: string | null;
}

export interface CourseLeaderboardResponse {
  courseId: number;
  courseCode: string;
  courseName: string;
  assignmentId?: number | null;
  assignmentCode?: string | null;
  totalAssignments: number;
  totalTests: number;
  entries: CourseLeaderboardEntry[];
}

export interface LeaderboardRow {
  rank: number;
  username: string;
  name: string;
  initials: string;
  score: number;
  trend?: 'up' | 'down' | 'same';
  testsPassed?: number;
  testsTotal?: number;
  assignmentsSolved?: number;
  totalAssignments?: number;
  attempts?: number;
  lastActive?: string;
  you?: boolean;
}

export interface NotificationItem {
  text: string;
  when: string;
  tone: 'amber' | 'ok' | 'violet';
}

