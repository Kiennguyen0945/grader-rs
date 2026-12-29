import { describe, expect, it } from 'vitest';
import { parseRoute } from './router';

describe('parseRoute', () => {
  it('parses teaching test-run preview route', () => {
    expect(parseRoute('#/teach/assignments/15/test-runs')).toEqual({
      name: 'teach-test-runs',
      assignmentId: 15,
    });
  });

  it('parses teaching tests, edit, and submissions routes', () => {
    expect(parseRoute('#/teach/assignments/15/tests')).toEqual({
      name: 'teach-tests',
      assignmentId: 15,
    });
    expect(parseRoute('#/teach/assignments/15/edit')).toEqual({
      name: 'teach-assignment',
      assignmentId: 15,
    });
    expect(parseRoute('#/teach/assignments/15/submissions')).toEqual({
      name: 'teach-queue',
      assignmentId: 15,
    });
  });

  it('parses student workspace route with query string', () => {
    expect(parseRoute('#/assignments/42?submission=9')).toEqual({
      name: 'workspace',
      assignmentId: 42,
    });
  });
});
