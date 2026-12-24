package com.example.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

class ExercisePilotTest {

  private GradingService gradingService;

  private static final String DIEM2D_DRIVER = """
      import java.util.Locale;
      import java.util.Scanner;

      public class Main {
          public static void main(String[] args) {
              Locale.setDefault(Locale.US);
              Scanner sc = new Scanner(System.in);
              int bx = sc.nextInt();
              int by = sc.nextInt();

              Diem2D o = new Diem2D();
              Diem2D a = new Diem2D(3, 4);
              Diem2D b = new Diem2D(bx, by);
              Diem2D c = new Diem2D(-b.GiaTriX(), -b.GiaiTriY());

              a.InDiem();
              b.InDiem();
              c.InDiem();
              System.out.println(b.KhoangCach(o));
              System.out.println(c.KhoangCach(b));
          }
      }
      """;

  private static final String OIL_POURING_DRIVER = """
      import solution

      def is_valid_move(s1, s2, cap_a, cap_b):
          a1, b1 = s1
          a2, b2 = s2
          if not (0 <= a2 <= cap_a and 0 <= b2 <= cap_b):
              return False
          pour_ab = min(a1, cap_b - b1)
          pour_ba = min(b1, cap_a - a1)
          legal_next = {
              (cap_a, b1),
              (a1, cap_b),
              (0, b1),
              (a1, 0),
              (a1 - pour_ab, b1 + pour_ab),
              (a1 + pour_ba, b1 - pour_ba),
          }
          return (a2, b2) in legal_next

      cap_a, cap_b, target = map(int, input().split())
      path = solution.solve_oil_pouring(cap_a, cap_b, target)

      if not isinstance(path, list) or len(path) == 0:
          print("INVALID: empty path")
      elif tuple(path[0]) != (0, 0):
          print("INVALID: must start at (0, 0)")
      elif path[-1][0] != target:
          print("INVALID: final state does not reach target")
      else:
          bad_step = None
          for i in range(len(path) - 1):
              if not is_valid_move(tuple(path[i]), tuple(path[i + 1]), cap_a, cap_b):
                  bad_step = i + 1
                  break
          if bad_step is not None:
              print(f"INVALID: illegal move at step {bad_step}")
          else:
              print("VALID")
      """;

  @BeforeEach
  void setUp() {
    gradingService = new GradingService();
  }

  @AfterEach
  void tearDown() {
    gradingService.shutdownExecutor();
  }

  private GradingJobRequest createJob(
      String language,
      String sourceCode,
      List<TestRequest> tests,
      String comparisonMode,
      String driverCode) {
    SubmissionRequest submission = new SubmissionRequest(1L, sourceCode, language, "RUNNING", null);
    GradingRunRequest gradingRun = new GradingRunRequest(1L, "RUNNING", null, LocalDateTime.now(), null, null);
    return new GradingJobRequest(submission, gradingRun, tests, comparisonMode, null, null, driverCode);
  }

  @Test
  void deThiOOP1_diem2D_referenceSolution_returnsAccepted() throws Exception {
    String studentCode = """
        class Diem2D {
            private int x;
            private int y;

            public Diem2D() {
                this(0, 0);
            }

            public Diem2D(int h, int t) {
                this.x = h;
                this.y = t;
            }

            public void InDiem() {
                System.out.println("(" + x + "," + y + ")");
            }

            public int GiaTriX() {
                return x;
            }

            public int GiaiTriY() {
                return y;
            }

            public float KhoangCach(Diem2D m) {
                int dx = this.x - m.x;
                int dy = this.y - m.y;
                return (float) Math.sqrt(dx * dx + dy * dy);
            }
        }
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "3 4\n", "(3,4)\n(3,4)\n(-3,-4)\n5.0\n10.0", 4000L, 262144L),
        new TestRequest(2L, "1 2\n", "(3,4)\n(1,2)\n(-1,-2)\n2.236068\n4.472136", 4000L, 262144L));

    GradingResultResponse result = gradingService.grade(
        createJob("JAVA", studentCode, tests, "TOKEN_FLOAT", DIEM2D_DRIVER));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void deThiOOP1_diem2D_buggyDistance_returnsWrongAnswer() throws Exception {
    String buggyStudentCode = """
        class Diem2D {
            private int x;
            private int y;

            public Diem2D() { this(0, 0); }
            public Diem2D(int h, int t) { this.x = h; this.y = t; }
            public void InDiem() { System.out.println("(" + x + "," + y + ")"); }
            public int GiaTriX() { return x; }
            public int GiaiTriY() { return y; }

            public float KhoangCach(Diem2D m) {
                // Bug: Manhattan distance instead of Euclidean distance
                return Math.abs(this.x - m.x) + Math.abs(this.y - m.y);
            }
        }
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "3 4\n", "(3,4)\n(3,4)\n(-3,-4)\n5.0\n10.0", 4000L, 262144L));

    GradingResultResponse result = gradingService.grade(
        createJob("JAVA", buggyStudentCode, tests, "TOKEN_FLOAT", DIEM2D_DRIVER));

    assertEquals("WRONG_ANSWER", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
  }

  @Test
  void deThiOOP1_diem2D_missingRequiredMethod_returnsCompileError() throws Exception {
    String invalidContractCode = """
        class Diem2D {
            private int x, y;
            public Diem2D() { this(0, 0); }
            public Diem2D(int h, int t) { this.x = h; this.y = t; }
            public void InDiem() { System.out.println("(" + x + "," + y + ")"); }
            public int GiaTriX() { return x; }
            public int GiaiTriY() { return y; }
            // Bug: wrong method name (distance instead of KhoangCach)
            public float distance(Diem2D m) { return 0; }
        }
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "3 4\n", "(3,4)\n(3,4)\n(-3,-4)\n5.0\n10.0", 4000L, 262144L));

    GradingResultResponse result = gradingService.grade(
        createJob("JAVA", invalidContractCode, tests, "TOKEN_FLOAT", DIEM2D_DRIVER));

    assertEquals("COMPILE_ERROR", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
  }

  @Test
  void lab3_oilPouring_validPathFillFiveFirst_returnsAccepted() throws Exception {
    String studentCode = """
        from collections import deque

        def solve_oil_pouring(cap_a, cap_b, target):
            start = (0, 0)
            q = deque([(start, [start])])
            visited = {start}
            while q:
                (a, b), path = q.popleft()
                if a == target:
                    return path
                pour_ab = min(a, cap_b - b)
                pour_ba = min(b, cap_a - a)
                next_states = [
                    (cap_a, b),
                    (a, cap_b),
                    (0, b),
                    (a, 0),
                    (a - pour_ab, b + pour_ab),
                    (a + pour_ba, b - pour_ba),
                ]
                for nxt in next_states:
                    if nxt not in visited:
                        visited.add(nxt)
                        q.append((nxt, path + [nxt]))
            return []
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "5 3 4\n", "VALID", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(
        createJob("PYTHON", studentCode, tests, "NORMALIZED_LINES", OIL_POURING_DRIVER));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void lab3_oilPouring_differentValidPathFillThreeFirst_returnsAccepted() throws Exception {
    String studentCode = """
        def solve_oil_pouring(cap_a, cap_b, target):
            # Different valid sequence (fills 3L jug first)
            return [(0, 0), (0, 3), (3, 0), (3, 3), (5, 1), (0, 1), (1, 0), (1, 3), (4, 0)]
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "5 3 4\n", "VALID", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(
        createJob("PYTHON", studentCode, tests, "NORMALIZED_LINES", OIL_POURING_DRIVER));

    assertEquals("ACCEPTED", result.submission().status());
    assertEquals(10.0, result.submission().submissionGrade());
  }

  @Test
  void lab3_oilPouring_illegalJump_returnsWrongAnswerWithReason() throws Exception {
    String buggyStudentCode = """
        def solve_oil_pouring(cap_a, cap_b, target):
            # Cheating / invalid state jump directly to target
            return [(0, 0), (4, 0)]
        """;

    List<TestRequest> tests = List.of(
        new TestRequest(1L, "5 3 4\n", "VALID", 2000L, 65536L));

    GradingResultResponse result = gradingService.grade(
        createJob("PYTHON", buggyStudentCode, tests, "NORMALIZED_LINES", OIL_POURING_DRIVER));

    assertEquals("WRONG_ANSWER", result.submission().status());
    assertEquals(0.0, result.submission().submissionGrade());
    assertTrue(result.submissionTestResponses().get(0).actualOutput().startsWith("INVALID: illegal move"));
  }
}
