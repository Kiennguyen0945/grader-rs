package com.example.runner;

import java.util.Arrays;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.lang.reflect.Array;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collector;

import jakarta.annotation.PreDestroy;
import com.example.runner.model.GradingJobRequest;
import com.example.runner.model.GradingResultResponse;
import com.example.runner.model.GradingRunRequest;
import com.example.runner.model.GradingRunResponse;
import com.example.runner.model.SubmissionRequest;
import com.example.runner.model.SubmissionResponse;
import com.example.runner.model.SubmissionTestResponse;
import com.example.runner.model.TestRequest;

public class GradingService {
  private final ExecutorService executor = Executors.newCachedThreadPool();

  public GradingResultResponse grade(GradingJobRequest request) throws IOException {

    Integer PROCESS_TIMEOUT_SECONDS = 30;

    Long submissionId = request.submission().submissionId();
    Long gradingRunId = request.gradingRun().gradingRunId();
    List<TestRequest> tests = request.tests();

    String submissionStatus = request.submission().status();
    Double submissionGrade = request.submission().submissionGrade();

    String gradingRunStatus = request.gradingRun().status();
    Double gradingRunGrade = request.gradingRun().gradingRunGrade();

    LocalDateTime startedAt = LocalDateTime.now();
    LocalDateTime finishedAt;

    int passedTestCases = 0;
    int totalTestCases = tests.size();

    SubmissionResponse submissionResponse = new SubmissionResponse(submissionId,
        request.submission().programmingLanguage(), submissionStatus, submissionGrade);
    GradingRunResponse gradingRunResponse = new GradingRunResponse(gradingRunId, gradingRunStatus, gradingRunGrade,
        startedAt, null, null);

    Path tempDir = Files.createTempDirectory("runner-");
    try {
      List<SubmissionTestResponse> submissionTestResponses = addSubmissionTests(request.gradingRun(), tests);
      Path memoryFile = tempDir.resolve("memory-file");
      String programmingLanguage = request.submission().programmingLanguage();
      boolean hasDriver = request.driverCode() != null && !request.driverCode().isBlank();
      ProcessBuilder runBuilder;

      if ("JAVA".equalsIgnoreCase(programmingLanguage)) {
        // Combines tempDir with relative file name "Main.java", it doesn't create a new file -> if tempDir is /tmp/run-123, mainJava becomes /tmp/run-123/Main.java
        Path mainJava = tempDir.resolve("Main.java");
        ProcessBuilder compileBuilder;
        if (hasDriver) {
          Path solutionJava = tempDir.resolve("Solution.java");
          Files.writeString(solutionJava, request.submission().sourceCode());
          Files.writeString(mainJava, request.driverCode());
          compileBuilder = new ProcessBuilder(
              "javac",
              mainJava.toAbsolutePath().toString(),
              solutionJava.toAbsolutePath().toString());
        } else {
          // Creates the new file in the temporary Path -> writes sourceCode into it
          Files.writeString(mainJava, request.submission().sourceCode());
          compileBuilder = new ProcessBuilder("javac", mainJava.toAbsolutePath().toString());
        }
        Process compileProcess = compileBuilder.start();
        try {
          Future<String> compileErrorFuture = startStreamReader(compileProcess, compileProcess.getErrorStream());
          boolean finished = compileProcess.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);
          if (!finished) {
            stopProcess(compileProcess);
            compileErrorFuture.cancel(true);
            submissionStatus = "TIME_LIMIT_EXCEEDED";
            submissionGrade = 0.0D;

            gradingRunStatus = "COMPLETED";
            gradingRunGrade = 0.0D;
            finishedAt = LocalDateTime.now();
            submissionResponse = updateSubmission(submissionResponse, submissionStatus, submissionGrade);
            gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
                finishedAt, null);
            markSubmissionTestsAsFailed(submissionTestResponses);
            return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
          }
          int compileExitCode = compileProcess.exitValue();
          if (compileExitCode != 0) {
            String compileErrorString = getOutput(compileErrorFuture);
            submissionStatus = "COMPILE_ERROR";
            submissionGrade = 0.0D;

            gradingRunStatus = "COMPLETED";
            gradingRunGrade = 0.0D;
            finishedAt = LocalDateTime.now();

            submissionResponse = updateSubmission(submissionResponse, submissionStatus, submissionGrade);
            gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
                finishedAt, compileErrorString);
            markSubmissionTestsAsFailed(submissionTestResponses);
            return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
          }
        } catch (InterruptedException e) {
          submissionStatus = "SYSTEM_ERROR";
          submissionGrade = null;

          gradingRunStatus = "FAILED";
          finishedAt = LocalDateTime.now();

          Thread.currentThread().interrupt();
          submissionResponse = updateSubmission(submissionResponse, submissionStatus, submissionGrade);
          gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
              finishedAt, null);
          markSubmissionTestsAsFailed(submissionTestResponses);
          return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
        }
        runBuilder = new ProcessBuilder(
            "/usr/bin/time",
            "-f",
            "%M",
            "-o",
            memoryFile.toString(),
            "java",
            "-cp",
            tempDir.toAbsolutePath().toString(),
            "Main");
      } else if ("PYTHON".equalsIgnoreCase(programmingLanguage)) {
        Path mainPy = tempDir.resolve("main.py");
        if (hasDriver) {
          Path solutionPy = tempDir.resolve("solution.py");
          Files.writeString(solutionPy, request.submission().sourceCode());
          Files.writeString(mainPy, request.driverCode());
        } else {
          Files.writeString(mainPy, request.submission().sourceCode());
        }
        runBuilder = new ProcessBuilder(
            "/usr/bin/time",
            "-f",
            "%M",
            "-o",
            memoryFile.toString(),
            "python3",
            mainPy.toAbsolutePath().toString());
      } else {
        submissionStatus = "SYSTEM_ERROR";
        submissionGrade = null;

        gradingRunStatus = "FAILED";
        finishedAt = LocalDateTime.now();
        submissionResponse = updateSubmission(submissionResponse, submissionStatus, submissionGrade);
        gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
            finishedAt, null);
        markSubmissionTestsAsFailed(submissionTestResponses);
        return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
      }
      for (int i = 0; i < tests.size(); i++) {
        long start = System.nanoTime();
        Process runProcess = runBuilder.start();

        try {

          Future<String> outputFuture = startStreamReader(runProcess, runProcess.getInputStream());
          Future<String> errorFuture = startStreamReader(runProcess, runProcess.getErrorStream());
          try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(runProcess.getOutputStream()))) {
            if (tests.get(i).input() != null) {
              writer.write(tests.get(i).input());
            }
          }
          long timeoutMs = tests.get(i).timeLimitMs() != null ? tests.get(i).timeLimitMs() : 4000L;

          boolean finished = runProcess.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
          long durationMs = TimeUnit.NANOSECONDS.toMillis(
              System.nanoTime() - start);

          if (!finished) {
            stopProcess(runProcess);
            outputFuture.cancel(true);
            errorFuture.cancel(true);
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "TIME_LIMIT_EXCEEDED",
                    null,
                    null,
                    durationMs,
                    null));
            Files.deleteIfExists(memoryFile);
            continue;
          }
          String stdout;
          String stderr;
          try {
            stdout = getOutput(outputFuture);
            stderr = getOutput(errorFuture);
          } catch (OutputLimitExceededException e) {
            outputFuture.cancel(true);
            errorFuture.cancel(true);
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "OUTPUT_LIMIT_EXCEEDED",
                    null,
                    null,
                    durationMs,
                    null));
            continue;
          }
          int runExitCode = runProcess.exitValue();
          if (runExitCode != 0) {
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "RUNTIME_ERROR",
                    null,
                    null,
                    durationMs,
                    stderr));
            Files.deleteIfExists(memoryFile);
            continue;
          }
          Long peakMemoryKiB = null;
          try {
            peakMemoryKiB = Long.parseLong(Files.readString(memoryFile).trim());
          } catch (IOException | NumberFormatException e) {

            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "SYSTEM_ERROR",
                    null,
                    null,
                    durationMs,
                    null));
            continue;
          } finally {
            Files.deleteIfExists(memoryFile);
          }

          if (tests.get(i).memoryLimitKib() != null
              && peakMemoryKiB >= tests.get(i).memoryLimitKib()) {
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "MEMORY_LIMIT_EXCEEDED",
                    null,
                    peakMemoryKiB,
                    durationMs,
                    null));
            continue;
          }

          boolean passed = compareOutput(
              stdout,
              tests.get(i).expectedOutput(),
              request.comparisonMode(),
              request.floatAbsEps(),
              request.floatRelEps());

          if (passed) {
            passedTestCases += 1;
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "PASSED",
                    stdout,
                    peakMemoryKiB,
                    durationMs,
                    null));
            continue;
          } else {
            submissionTestResponses.set(
                i,
                updateSubmissionTest(
                    submissionTestResponses.get(i),
                    "WRONG_ANSWER",
                    stdout,
                    peakMemoryKiB,
                    durationMs,
                    null));
            continue;
          }

        } catch (InterruptedException e) {
          submissionStatus = "SYSTEM_ERROR";
          submissionGrade = null;

          gradingRunStatus = "FAILED";
          finishedAt = LocalDateTime.now();

          submissionTestResponses.set(
              i,
              updateSubmissionTest(
                  submissionTestResponses.get(i),
                  "SYSTEM_ERROR",
                  null,
                  null,
                  null,
                  null));
          Thread.currentThread().interrupt();
          submissionResponse = updateSubmission(submissionResponse, submissionStatus, submissionGrade);
          gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
              finishedAt, null);
          markSubmissionTestsAsFailed(submissionTestResponses);
          return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
        } finally {
          Files.deleteIfExists(memoryFile);
        }
      }

      submissionGrade = Math.round((passedTestCases * 10.0 / totalTestCases) * 10) / 10.0;
      gradingRunGrade = submissionGrade;
      String firstFailure = submissionTestResponses.stream()
          .map(SubmissionTestResponse::status)
          .filter(status -> !"PASSED".equals(status))
          .findFirst()
          .orElse(null);

      submissionStatus = firstFailure == null
          ? "ACCEPTED"
          : map(firstFailure);

      gradingRunStatus = "COMPLETED";
      finishedAt = LocalDateTime.now();

      submissionResponse = updateSubmission(submissionResponse, submissionStatus, gradingRunGrade);
      gradingRunResponse = updateGradingRun(gradingRunResponse, gradingRunStatus, gradingRunGrade, startedAt,
          finishedAt, null);
      return new GradingResultResponse(submissionResponse, gradingRunResponse, submissionTestResponses);
    } finally {
      try (var paths = Files.walk(tempDir)) {
        paths.sorted((first, second) -> second.compareTo(first))
            .forEach(path -> {
              try {
                Files.deleteIfExists(path);
              } catch (IOException e) {
                e.printStackTrace();
              }
            });
      }
    }
  }

  @PreDestroy
  public void shutdownExecutor() {
    executor.shutdownNow();
  }

  private void stopProcess(Process p) {
    p.descendants().forEach(ProcessHandle::destroyForcibly);
    p.destroyForcibly();
  }

  private List<SubmissionTestResponse> addSubmissionTests(
      GradingRunRequest gradingRunRquest,
      List<TestRequest> tests) {
    List<SubmissionTestResponse> submissionTestResponses = new ArrayList<>();
    for (TestRequest test : tests) {
      SubmissionTestResponse submissionTestResponse = new SubmissionTestResponse(
          gradingRunRquest.gradingRunId(),
          test.testId(),
          "QUEUED",
          null,
          null,
          null,
          null);
      submissionTestResponses.add(submissionTestResponse);
    }
    return submissionTestResponses;
  }

  private void markSubmissionTestsAsFailed(
      List<SubmissionTestResponse> submissionTestResponses) {
    if (submissionTestResponses.isEmpty()) {
      throw new IllegalStateException("No SubmissionTest was found.");
    }
    for (int i = 0; i < submissionTestResponses.size(); i++) {
      SubmissionTestResponse current = submissionTestResponses.get(i);
      SubmissionTestResponse updated = updateSubmissionTest(
          current,
          "NOT_RUN",
          null,
          null,
          null,
          null);
      submissionTestResponses.set(i, updated);
    }
  }

  private static class OutputLimitExceededException
      extends RuntimeException {
  }

  private Future<String> startStreamReader(Process process, InputStream stream) {
    return executor.submit(() -> {
      final long maxOutputCharacters = 1_000_000;
      StringBuilder output = new StringBuilder();
      char[] buffer = new char[4096];
      long totalCharacters = 0;

      try (Reader reader = new InputStreamReader(
          stream,
          StandardCharsets.UTF_8)) {

        int count;

        while ((count = reader.read(buffer)) != -1) {
          totalCharacters += count;

          if (totalCharacters > maxOutputCharacters) {
            stopProcess(process);
            throw new OutputLimitExceededException();
          }

          output.append(buffer, 0, count);
        }
      }

      return output.toString();
    });
  }

  private String getOutput(Future<String> outputFuture)
      throws IOException {
    try {
      return outputFuture.get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Output reading interrupted", e);

    } catch (ExecutionException e) {
      if (e.getCause() instanceof OutputLimitExceededException) {
        throw (OutputLimitExceededException) e.getCause();
      }

      throw new IOException("Output reading failed", e.getCause());
    }
  }

  private String map(String status) {
    return switch (status) {
      case "PASSED" -> "ACCEPTED";
      case "WRONG_ANSWER" -> "WRONG_ANSWER";
      case "COMPILE_ERROR" -> "COMPILE_ERROR";
      case "TIME_LIMIT_EXCEEDED" -> "TIME_LIMIT_EXCEEDED";
      case "MEMORY_LIMIT_EXCEEDED" -> "MEMORY_LIMIT_EXCEEDED";
      case "RUNTIME_ERROR" -> "RUNTIME_ERROR";
      case "SYSTEM_ERROR" -> "SYSTEM_ERROR";
      case "QUEUED" -> "QUEUED";
      case "RUNNING" -> "RUNNING";
      case "NOT_RUN" -> "NOT_RUN";
      case "OUTPUT_LIMIT_EXCEEDED" -> "OUTPUT_LIMIT_EXCEEDED";
      default -> null;
    };
  }

  boolean compareOutput(String actual, String expected, String comparisonMode) {
    return compareOutput(actual, expected, comparisonMode, null, null);
  }

  boolean compareOutput(
      String actual,
      String expected,
      String comparisonMode,
      Double floatAbsEps,
      Double floatRelEps) {
    String mode = (comparisonMode == null || comparisonMode.isBlank())
        ? "NORMALIZED_LINES"
        : comparisonMode.trim().toUpperCase();
    double absEps = (floatAbsEps != null && Double.isFinite(floatAbsEps) && floatAbsEps >= 0.0)
        ? floatAbsEps
        : 1e-4;
    double relEps = (floatRelEps != null && Double.isFinite(floatRelEps) && floatRelEps >= 0.0)
        ? floatRelEps
        : 1e-4;
    return switch (mode) {
      case "EXACT" -> actual != null && actual.equals(expected);
      case "TOKEN_FLOAT" -> compareTokensFloat(actual, expected, absEps, relEps);
      case "UNORDERED_LINES" -> unorderedLines(actual, expected);
      case "NORMALIZED_LINES" -> normalizeLines(actual).equals(normalizeLines(expected));
      default -> normalizeLines(actual).equals(normalizeLines(expected));
    };
  }

  // package-private (not private) so unit tests in this package can call it
  String normalizeLines(String s) {
    if (s == null)
      return "";

    List<String> normalized = s.replace("\r\n", "\n").replace("\r", "\n").lines().map(String::stripTrailing)
        .toList();

    int start = 0;
    int end = normalized.size();

    while (start < end && normalized.get(start).isEmpty()) {
      start++;
    }
    while (end > start && normalized.get(end - 1).isEmpty()) {
      end--;
    }

    return String.join("\n", normalized.subList(start, end));

  }
  // absEps = absolute tolerance -> Pass if the numbers are close in raw distance:
  // |actual - expected| ≤ absEps
  // relEps = relative tolerance -> Pass if the numbers are close relative to the
  // size of the expected value: |actual - expected| ≤ relEps × |expected|

  boolean compareTokensFloat(String a, String e, double absEps, double relEps) {
    if (a == null || e == null) {
      return false;
    }
    // trim() removes trailing spaces -> " 2 4 " -> "2 4"
    String trimA = a.trim();
    String trimE = e.trim();
    // creates new tokens for actual and expected output
    // If a or e isEmpty then creates a new String[0], if not then splits by `\\s+`
    // (whitespace + more)
    String[] tokensA = trimA.isEmpty() ? new String[0] : trimA.split("\\s+");
    String[] tokensE = trimE.isEmpty() ? new String[0] : trimE.split("\\s+");

    if (tokensA.length != tokensE.length) {
      return false;
    }

    int i = 0;
    while (i < tokensA.length) {
      double actual;
      double expected;
      try {
        actual = Double.parseDouble(tokensA[i]);
        expected = Double.parseDouble(tokensE[i]);
      } catch (NumberFormatException err) {
        if (tokensA[i].equals(tokensE[i])) {
          i++;
          continue;
        }
        return false;
      }

      if (!Double.isFinite(actual) || !Double.isFinite(expected)) {
        return false;
      }

      double diff = Math.abs(actual - expected);
      boolean okAbs = diff <= absEps;
      boolean okRel = diff <= relEps * Math.abs(expected);
      if (!okAbs && !okRel) {
        return false; // fail immediately if this token doesn't match
      }
      i++;
    }

    return true; // all tokens matched
  }

  // This function solves the problem that returns a collection of result where
  // which order the rows is printed doesn't matter
  // input: actual output: ["banana", "apple"] - expected output: ["apple",
  // "banana"]
  // -> sorts and compares two List

  boolean unorderedLines(String a, String e) {
    if (a == null || e == null) {
      return false;
    }

    List<String> linesA = a.lines().map(String::stripTrailing).filter(l -> !l.isEmpty()).sorted().toList();
    List<String> linesE = e.lines().map(String::stripTrailing).filter(l -> !l.isEmpty()).sorted().toList();

    return linesA.equals(linesE);
  }

  boolean exact(String a, String e) {
    return a.equals(e);
  }

  private SubmissionTestResponse updateSubmissionTest(
      SubmissionTestResponse existing,
      String status,
      String actualOutput,
      Long memoryUsedKib,
      Long executionTimeMs,
      String stderr) {
    return new SubmissionTestResponse(
        existing.gradingRunId(),
        existing.testId(),
        status != null ? status : existing.status(),
        actualOutput != null ? actualOutput : existing.actualOutput(),
        memoryUsedKib != null ? memoryUsedKib : existing.memoryUsedKib(),
        executionTimeMs != null ? executionTimeMs : existing.executionTimeMs(),
        stderr != null ? stderr : existing.stderr());
  }

  private SubmissionResponse updateSubmission(
      SubmissionResponse existing,
      String status,
      Double grade) {
    return new SubmissionResponse(
        existing.submissionId(),
        existing.programmingLanguage(),
        status != null ? status : existing.status(),
        grade != null ? grade : existing.submissionGrade());
  }

  private GradingRunResponse updateGradingRun(
      GradingRunResponse existing,
      String status,
      Double grade,
      LocalDateTime startedAt,
      LocalDateTime finishedAt,
      String errorString) {
    return new GradingRunResponse(
        existing.gradingRunId(),
        status != null ? status : existing.status(),
        grade != null ? grade : existing.gradingRunGrade(),
        startedAt != null ? startedAt : existing.startedAt(),
        finishedAt != null ? finishedAt : existing.finishedAt(),
        errorString != null ? errorString : existing.errorString());
  }

}
