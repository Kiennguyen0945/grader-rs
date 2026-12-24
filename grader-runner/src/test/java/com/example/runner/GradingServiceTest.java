package com.example.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.runner.model.GradingJobRequest;
import com.example.runner.model.GradingResultResponse;
import com.example.runner.model.GradingRunRequest;
import com.example.runner.model.SubmissionRequest;
import com.example.runner.model.TestRequest;

class GradingServiceTest {

  private GradingService gradingService;

  @BeforeEach
  void setUp() {
    gradingService = new GradingService();
  }

  @AfterEach
  void tearDown() {
    gradingService.shutdownExecutor();
  }

  private GradingJobRequest createJob(String language, String sourceCode, List<TestRequest> tests) {
    return createJob(language, sourceCode, tests, null);
  }

  private GradingJobRequest createJob(String language, String sourceCode, List<TestRequest> tests, String comparisonMode) {
    return createJob(language, sourceCode, tests, comparisonMode, null);
  }

  private GradingJobRequest createJob(
      String language,
      String sourceCode,
      List<TestRequest> tests,
      String comparisonMode,
      String driverCode) {
    return createJob(language, sourceCode, tests, comparisonMode, null, null, driverCode);
  }

  private GradingJobRequest createJob(
      String language,
      String sourceCode,
      List<TestRequest> tests,
      String comparisonMode,
      Double floatAbsEps,
      Double floatRelEps,
      String driverCode) {
    SubmissionRequest submission = new SubmissionRequest(1L, sourceCode, language, "RUNNING", null);
    GradingRunRequest gradingRun = new GradingRunRequest(1L, "RUNNING", null, LocalDateTime.now(), null, null);
    return new GradingJobRequest(submission, gradingRun, tests, comparisonMode, floatAbsEps, floatRelEps, driverCode);
  }

  @Test
  void grade_pythonAccepted_returnsPassedAndNullError() throws Exception {
    String sourceCode = """
        a, b = map(int, input().split())
        print(a + b)
        """;
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "2 3\n", "5", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
    assertNull(result.gradingRun().errorString());
    assertEquals("PASSED", result.submissionTestResponses().get(0).status());
    assertEquals("5\n", result.submissionTestResponses().get(0).actualOutput());
    assertNull(result.submissionTestResponses().get(0).stderr());
  }

  @Test
  void grade_pythonWrongAnswer_returnsWrongAnswerAndNullError() throws Exception {
    String sourceCode = """
        a, b = map(int, input().split())
        print(a + b)
        """;
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "2 3\n", "6", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests));

    assertEquals("WRONG_ANSWER", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
    assertNull(result.gradingRun().errorString());
    assertEquals("WRONG_ANSWER", result.submissionTestResponses().get(0).status());
    assertEquals("5\n", result.submissionTestResponses().get(0).actualOutput());
    assertNull(result.submissionTestResponses().get(0).stderr());
  }

  @Test
  void grade_pythonCompileError_returnsCompileErrorAndNotNullError() throws Exception {
    String sourceCode = """
        a, b  map(int, input().split())
        print(a + b)
        """;
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "2 3\n", "5", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests));

    assertEquals("RUNTIME_ERROR", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
    assertNull(result.gradingRun().errorString());
    assertEquals("RUNTIME_ERROR", result.submissionTestResponses().get(0).status());
    assertEquals(null, result.submissionTestResponses().get(0).actualOutput());
    assertNotNull(result.submissionTestResponses().get(0).stderr());
  }

  @Test
  void grade_pythonTokenFloatMode_returnsAcceptedWithinTolerance() throws Exception {
    String sourceCode = "print('Distance: 4.99999')\n";
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "", "Distance: 5.0", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests, "TOKEN_FLOAT"));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void grade_pythonTokenFloatMode_respectsCustomTolerance() throws Exception {
    String sourceCode = "print('0.0104')\n";
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "", "0.01", 2000L, 65536L));

    GradingResultResponse strictResult = gradingService.grade(
        createJob("PYTHON", sourceCode, tests, "TOKEN_FLOAT", 1e-4, 1e-4, null));
    assertEquals("WRONG_ANSWER", strictResult.submission().status());

    GradingResultResponse relaxedResult = gradingService.grade(
        createJob("PYTHON", sourceCode, tests, "TOKEN_FLOAT", 1e-3, 0.0, null));
    assertEquals("ACCEPTED", relaxedResult.submission().status());
    assertEquals(10.0, relaxedResult.submission().submissionGrade());
  }

  @Test
  void grade_pythonUnorderedLinesMode_returnsAcceptedRegardlessOfOrder() throws Exception {
    String sourceCode = "print('Chi Kha')\nprint('An Gioi')\n";
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "", "An Gioi\nChi Kha", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests, "UNORDERED_LINES"));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void grade_pythonExactMode_rejectsTrailingNewlineMismatch() throws Exception {
    String sourceCode = "print('5')\n";
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "", "5", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(createJob("PYTHON", sourceCode, tests, "EXACT"));

    assertEquals("WRONG_ANSWER", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
  }

  @Test
  void grade_pythonWithDriverCode_runsDriverAgainstSolution() throws Exception {
    String studentCode = """
        def add(a, b):
            return a + b
        """;
    String driverCode = """
        import solution
        a, b = map(int, input().split())
        print(solution.add(a, b))
        """;
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "2 3\n", "5", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(
        createJob("PYTHON", studentCode, tests, "NORMALIZED_LINES", driverCode));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void grade_javaWithDriverCode_compilesAndRunsBothFiles() throws Exception {
    String studentCode = """
        class Solution {
            static double distance(int x1, int y1, int x2, int y2) {
                int dx = x1 - x2;
                int dy = y1 - y2;
                return Math.sqrt(dx * dx + dy * dy);
            }
        }
        """;
    String driverCode = """
        import java.util.Scanner;
        public class Main {
            public static void main(String[] args) {
                Scanner sc = new Scanner(System.in);
                System.out.println(Solution.distance(
                    sc.nextInt(), sc.nextInt(), sc.nextInt(), sc.nextInt()));
            }
        }
        """;
    List<TestRequest> tests = List.of(
        new TestRequest(1L, "0 0 3 4\n", "5.0", 4000L, 262144L));

    GradingResultResponse result = gradingService.grade(
        createJob("JAVA", studentCode, tests, "TOKEN_FLOAT", driverCode));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }
}
