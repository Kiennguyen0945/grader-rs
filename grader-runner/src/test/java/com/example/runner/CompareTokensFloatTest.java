package com.example.runner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompareTokensFloatTest {

  // compareTokensFloat is a pure function and never touches the executor,
  // so no setUp/tearDown (shutdownExecutor) is needed here.
  private final GradingService gradingService = new GradingService();

  @Test
  void compareTokensFloat_nullInputs_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat(null, "1.0", 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat("1.0", null, 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat(null, null, 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_bothEmptyOrBlank_returnsTrue() {
    assertTrue(gradingService.compareTokensFloat("", "", 1e-6, 1e-6));
    assertTrue(gradingService.compareTokensFloat("   \n\t ", "  ", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_oneEmptyOneNonEmpty_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("", "1.0", 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat("1.0", "   ", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_exactMatchSingleAndMultiple_returnsTrue() {
    assertTrue(gradingService.compareTokensFloat("3.14", "3.14", 0.0, 0.0));
    assertTrue(gradingService.compareTokensFloat("1.0 2.5 -3.75", "1.0 2.5 -3.75", 0.0, 0.0));
  }

  @Test
  void compareTokensFloat_differentWhitespace_returnsTrue() {
    assertTrue(gradingService.compareTokensFloat("  1.0\t\t2.0\n3.0  ", "1.0 2.0 3.0", 1e-6, 1e-6));
    assertTrue(gradingService.compareTokensFloat("1\r\n2\r\n3", "1 2 3", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_differentTokenCount_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("1.0 2.0", "1.0 2.0 3.0", 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat("1.0 2.0 3.0", "1.0 2.0", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_nonNumericToken_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("abc", "1.0", 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat("1.0", "abc", 1e-6, 1e-6));
    assertFalse(gradingService.compareTokensFloat("1.0 foo", "1.0 2.0", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_withinAbsEpsNearZero_returnsTrue() {
    // relEps * 0 == 0, so this only passes because of absEps
    assertTrue(gradingService.compareTokensFloat("0.0005", "0.0", 0.001, 0.0));
    assertTrue(gradingService.compareTokensFloat("4.99", "5.0", 0.01, 0.0));
  }

  @Test
  void compareTokensFloat_outsideBothTolerances_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("4.98", "5.0", 0.01, 0.0));
    assertFalse(gradingService.compareTokensFloat("0.002", "0.0", 0.001, 0.1));
  }

  @Test
  void compareTokensFloat_withinRelEpsForLargeNumbers_returnsTrue() {
    // diff = 5.0 > absEps (1e-6), but diff <= 1e-5 * 1_000_000 (10.0)
    assertTrue(gradingService.compareTokensFloat("1000005.0", "1000000.0", 1e-6, 1e-5));
    // Negative expected value: Math.abs(expected) keeps allowed margin positive
    assertTrue(gradingService.compareTokensFloat("-9.95", "-10.0", 0.0, 0.01));
  }

  @Test
  void compareTokensFloat_outsideRelEpsForLargeNumbers_returnsFalse() {
    // diff = 20.0 > relEps * 1_000_000 (10.0)
    assertFalse(gradingService.compareTokensFloat("1000020.0", "1000000.0", 1e-6, 1e-5));
    assertFalse(gradingService.compareTokensFloat("-9.8", "-10.0", 0.0, 0.01));
  }

  @Test
  void compareTokensFloat_firstMatchesSecondFails_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("1.0 999.0", "1.0 2.0", 1e-6, 1e-6));
  }

  @Test
  void compareTokensFloat_scientificNotation_returnsTrue() {
    assertTrue(gradingService.compareTokensFloat("1e-6", "0.000001", 1e-9, 1e-9));
    assertTrue(gradingService.compareTokensFloat("1.5E3", "1500.0", 1e-9, 1e-9));
  }

  @Test
  void compareTokensFloat_nanAndInfinity_returnsFalse() {
    assertFalse(gradingService.compareTokensFloat("NaN", "NaN", 1.0, 1.0));
    assertFalse(gradingService.compareTokensFloat("Infinity", "Infinity", 1.0, 1.0));
    assertFalse(gradingService.compareTokensFloat("Infinity", "1.0", 1.0, 1.0));
  }

}
