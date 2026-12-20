package com.example.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NormalizeLinesTest {

  // normalizeLines is a pure function of its input and never touches the
  // executor, so no setUp/tearDown (shutdownExecutor) is needed here.
  private final GradingService gradingService = new GradingService();

  @Test
  void normalizeLines_null_returnsEmptyString() {
    assertEquals("", gradingService.normalizeLines(null));
  }

  @Test
  void normalizeLines_empty_returnsEmptyString() {
    assertEquals("", gradingService.normalizeLines(""));
  }

  @Test
  void normalizeLines_plainLines_unchanged() {
    assertEquals("2\n3", gradingService.normalizeLines("2\n3"));
  }

  @Test
  void normalizeLines_singleLineNoNewline_unchanged() {
    assertEquals("5", gradingService.normalizeLines("5"));
  }

  @Test
  void normalizeLines_trailingSpaceAndTabPerLine_removed() {
    // "2 \n3" -> "2", "3"
    assertEquals("2\n3", gradingService.normalizeLines("2 \n3"));
    assertEquals("2\n3", gradingService.normalizeLines("2\t \n3 \t\n"));
  }

  @Test
  void normalizeLines_leadingSpaces_preserved() {
    // stripTrailing() only touches the end of each line
    assertEquals(" 2\n3", gradingService.normalizeLines(" 2\n3"));
  }

  @Test
  void normalizeLines_crlfAndCr_normalizedToLf() {
    assertEquals("2\n3", gradingService.normalizeLines("2\r\n3\r\n"));
    assertEquals("2\n3", gradingService.normalizeLines("2\r3\r"));
    assertEquals("2\n3\n4", gradingService.normalizeLines("2\r\n3\r4\n"));
  }

  @Test
  void normalizeLines_leadingBlankLines_dropped() {
    assertEquals("2\n3", gradingService.normalizeLines("\n\n2\n3"));
    // a whitespace-only line becomes "" after stripTrailing, so it is dropped too
    assertEquals("2\n3", gradingService.normalizeLines("  \n2\n3"));
  }

  @Test
  void normalizeLines_trailingBlankLines_dropped() {
    assertEquals("2\n3", gradingService.normalizeLines("2\n3\n\n"));
    assertEquals("2\n3", gradingService.normalizeLines("2\n3\n"));
  }

  @Test
  void normalizeLines_interiorBlankLine_preserved() {
    assertEquals("2\n\n3", gradingService.normalizeLines("2 \n\n3"));
  }

  @Test
  void normalizeLines_allBlankOrWhitespace_returnsEmptyString() {
    assertEquals("", gradingService.normalizeLines("\n\n"));
    assertEquals("", gradingService.normalizeLines(" \n\t\n"));
    assertEquals("", gradingService.normalizeLines("   "));
  }

}
