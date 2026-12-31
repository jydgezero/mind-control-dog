package com.mindcontroldog.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GuoJianingExamTest {
	@Test
	void passesDirectlyAfterThreeGameDaysWithoutTanZhanMindControlEvenWithZeroProgress() {
		assertTrue(GuoJianingEntity.hasThreeDaysWithoutMindControl(GuoJianingEntity.THREE_DAYS_TICKS, 0));
		assertEquals(
			GuoJianingEntity.EXAM_PASSED,
			GuoJianingEntity.evaluateExamOutcome(
				0.0D,
				GuoJianingEntity.THREE_DAYS_TICKS,
				0,
				GuoJianingEntity.THREE_DAYS_TICKS,
				0
			)
		);
	}

	@Test
	void passesDirectlyAfterThreeUninterruptedNightsWithoutMindControl() {
		assertTrue(GuoJianingEntity.hasThreeDaysWithoutMindControl(60000L, 3));
		assertEquals(
			GuoJianingEntity.EXAM_PASSED,
			GuoJianingEntity.evaluateExamOutcome(1.5D, 60000L, 3, 60000L, 3)
		);
	}

	@Test
	void failsAtDayThreeWhenMindControlledByTanZhanAndProgressBelowThreshold() {
		assertFalse(GuoJianingEntity.hasThreeDaysWithoutMindControl(57000L, 2));
		assertEquals(
			GuoJianingEntity.EXAM_FAILED,
			GuoJianingEntity.evaluateExamOutcome(
				2.9D,
				GuoJianingEntity.THREE_DAYS_TICKS,
				3,
				57000L,
				2
			)
		);
	}

	@Test
	void passesImmediatelyWhenStudyProgressReachesThreshold() {
		assertEquals(
			GuoJianingEntity.EXAM_PASSED,
			GuoJianingEntity.evaluateExamOutcome(3.1D, 48000L, 2, 10000L, 0)
		);
	}

	@Test
	void staysPreparingBeforeThreeDaysWithoutMindControlAndBelowPassThreshold() {
		assertFalse(GuoJianingEntity.hasThreeDaysWithoutMindControl(GuoJianingEntity.THREE_DAYS_TICKS - 1L, 2));
		assertEquals(
			GuoJianingEntity.EXAM_PREPARING,
			GuoJianingEntity.evaluateExamOutcome(
				2.5D,
				GuoJianingEntity.THREE_DAYS_TICKS - 1L,
				2,
				GuoJianingEntity.THREE_DAYS_TICKS - 1L,
				2
			)
		);
	}
}
