package com.example.runner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UnorderedLinesTest {

  private final GradingService gradingService = new GradingService();

  @Test
  void unorderedLines_nullInputs_returnsFalse() {
    assertFalse(gradingService.unorderedLines(null, "a"));
    assertFalse(gradingService.unorderedLines("a", null));
    assertFalse(gradingService.unorderedLines(null, null));
  }

  @Test
  void unorderedLines_bothEmptyOrBlank_returnsTrue() {
    assertTrue(gradingService.unorderedLines("", ""));
    assertTrue(gradingService.unorderedLines("   \n\t\r\n  ", ""));
  }

  @Test
  void unorderedLines_oneEmptyOneNonEmpty_returnsFalse() {
    assertFalse(gradingService.unorderedLines("", "An Gioi"));
    assertFalse(gradingService.unorderedLines("An Gioi", "   \n  "));
  }

  @Test
  void unorderedLines_sameOrder_returnsTrue() {
    assertTrue(gradingService.unorderedLines("An Gioi\nChi Kha", "An Gioi\nChi Kha"));
  }

  @Test
  void unorderedLines_differentOrder_returnsTrue() {
    assertTrue(gradingService.unorderedLines("Chi Kha\nAn Gioi", "An Gioi\nChi Kha"));
    assertTrue(gradingService.unorderedLines("C\nA\nB", "A\nB\nC"));
  }

  @Test
  void unorderedLines_trailingSpacesAndLineEndings_returnsTrue() {
    assertTrue(gradingService.unorderedLines("Chi Kha   \r\nAn Gioi\t\r", "An Gioi\nChi Kha"));
  }

  @Test
  void unorderedLines_ignoresOuterAndInternalBlankLines_returnsTrue() {
    assertTrue(gradingService.unorderedLines("\nChi Kha\n\nAn Gioi\n   \n", "An Gioi\nChi Kha"));
  }

  @Test
  void unorderedLines_preservesDuplicateCounts() {
    assertTrue(gradingService.unorderedLines("An\nBob\nAn", "An\nAn\nBob"));
    assertFalse(gradingService.unorderedLines("An\nBob\nBob", "An\nAn\nBob"));
  }

  @Test
  void unorderedLines_differentLineCount_returnsFalse() {
    assertFalse(gradingService.unorderedLines("An Gioi\nBinh Kem\nChi Kha", "An Gioi\nChi Kha"));
    assertFalse(gradingService.unorderedLines("An Gioi", "An Gioi\nChi Kha"));
  }

  @Test
  void unorderedLines_leadingSpacesPreserved() {
    assertFalse(gradingService.unorderedLines("  An Gioi\nChi Kha", "An Gioi\nChi Kha"));
  }

  @Test
  void unorderedLines_caseSensitive() {
    assertFalse(gradingService.unorderedLines("an gioi\nchi kha", "An Gioi\nChi Kha"));
  }

}
