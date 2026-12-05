package ntu.ntth.grandsoniq.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class DateTimeUtilsTest {

    @Test
    fun `formatTrackDuration formats seconds minutes and clamps negative`() {
        assertEquals("0:00", DateTimeUtils.formatTrackDuration(-5_000L))
        assertEquals("0:00", DateTimeUtils.formatTrackDuration(0L))
        assertEquals("0:09", DateTimeUtils.formatTrackDuration(9_000L))
        assertEquals("3:25", DateTimeUtils.formatTrackDuration(205_000L))
        assertEquals("12:04", DateTimeUtils.formatTrackDuration(724_000L))
    }

    @Test
    fun `formatCountdown formats mm_ss and hh_mm_ss rounding up partial seconds`() {
        assertEquals("00:00", DateTimeUtils.formatCountdown(0L))
        assertEquals("00:00", DateTimeUtils.formatCountdown(-1_000L))
        assertEquals("00:01", DateTimeUtils.formatCountdown(1L))
        assertEquals("05:00", DateTimeUtils.formatCountdown(300_000L))
        assertEquals("1:00:00", DateTimeUtils.formatCountdown(3_600_000L))
        assertEquals("1:01:05", DateTimeUtils.formatCountdown(3_665_000L))
    }

    @Test
    fun `formatTotalMinutes and formatFollowerCount format readable values`() {
        assertEquals(0L, DateTimeUtils.formatTotalMinutes(-100L))
        assertEquals(4L, DateTimeUtils.formatTotalMinutes(245_000L))
        assertEquals("950", DateTimeUtils.formatFollowerCount(950L))
        assertEquals("1.5 N", DateTimeUtils.formatFollowerCount(1_500L))
        assertEquals("2.3 Tr", DateTimeUtils.formatFollowerCount(2_300_000L))
    }

    @Test
    fun `formatRelativeTime formats minutes hours and invalid epoch cleanly`() {
        val now = 1_700_000_000_000L
        assertEquals("", DateTimeUtils.formatRelativeTime(0L, now))
        assertEquals("Vừa xong", DateTimeUtils.formatRelativeTime(now - 20_000L, now))
        assertEquals("5 phút trước", DateTimeUtils.formatRelativeTime(now - 5 * 60_000L, now))
        assertEquals("3 giờ trước", DateTimeUtils.formatRelativeTime(now - 3 * 3_600_000L, now))
    }
}
