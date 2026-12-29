import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TestCasesView } from './TestCasesView';
import { CrumbProvider } from '../state/crumb';
import { data } from '../data';

vi.mock('../data', () => ({
  data: {
    assignment: vi.fn(),
    assignments: vi.fn(),
    tests: vi.fn(),
    updateTest: vi.fn(),
    createTest: vi.fn(),
    deleteTest: vi.fn(),
  },
}));

describe('TestCasesView', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(data.assignment).mockResolvedValue({
      id: 1,
      courseId: 10,
      code: 'HW1',
      title: 'Homework 1',
      assignmentStatus: 'PUBLISHED',
      sampleTestCases: [],
    });
    vi.mocked(data.assignments).mockResolvedValue([
      {
        id: 1,
        courseId: 10,
        code: 'HW1',
        title: 'Homework 1',
        assignmentStatus: 'PUBLISHED',
        submissionCount: 3,
      },
    ]);
    vi.mocked(data.tests).mockResolvedValue([
      {
        testId: 101,
        name: 'Hidden edge case',
        input: '1 2',
        expectedOutput: '3',
        isPublic: false,
        displayOrder: 1,
        timeLimitMs: 2000,
        memoryLimitKib: 262144,
      },
    ]);
    vi.mocked(data.updateTest).mockResolvedValue({
      testId: 101,
      name: 'Hidden edge case',
      input: '1 2',
      expectedOutput: '3',
      isPublic: true,
      displayOrder: 1,
      timeLimitMs: 2000,
      memoryLimitKib: 262144,
    });
  });

  it('allows toggling Public/Private when student submissions exist', async () => {
    const user = userEvent.setup();
    render(
      <CrumbProvider>
        <TestCasesView assignmentId={1} />
      </CrumbProvider>,
    );

    const publicBtn = await screen.findByRole('button', { name: 'Public' });
    expect(publicBtn).toBeEnabled();
    await user.click(publicBtn);

    expect(data.updateTest).toHaveBeenCalledWith(1, 101, { isPublic: true });
  });

  it('keeps Name editable while locking grading fields and Add/Delete when submissions exist', async () => {
    const user = userEvent.setup();
    render(
      <CrumbProvider>
        <TestCasesView assignmentId={1} />
      </CrumbProvider>,
    );

    const editBtn = await screen.findByRole('button', { name: 'Edit' });
    expect(screen.getByRole('button', { name: 'Add test case' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Delete' })).toBeDisabled();

    await user.click(editBtn);

    expect(screen.getByLabelText('Name')).toBeEnabled();
    expect(screen.getByLabelText('Input')).toBeDisabled();
    expect(screen.getByLabelText('Expected output')).toBeDisabled();
    expect(screen.getByLabelText('Time limit (ms)')).toBeDisabled();
    expect(screen.getByLabelText('Memory limit (MB)')).toBeDisabled();
  });
});
