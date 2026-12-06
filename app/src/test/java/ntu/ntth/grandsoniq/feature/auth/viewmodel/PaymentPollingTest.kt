package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ntu.ntth.grandsoniq.feature.auth.data.PaymentError
import ntu.ntth.grandsoniq.feature.auth.data.PaymentOrderStatus
import ntu.ntth.grandsoniq.feature.auth.data.PaymentResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentPollingTest {
    @Test
    fun returningWithoutDeepLinkStopsAfterThreePendingChecks() = runTest {
        val calls = mutableListOf<Long>()
        val result = pollPaymentStatus(PaymentCheckMode.RESUME) {
            calls += testScheduler.currentTime
            PaymentResult.Success(PaymentOrderStatus.PENDING)
        }
        assertEquals(listOf(0L, 2_000L, 4_000L), calls)
        assertEquals(PaymentResult.Success(PaymentOrderStatus.PENDING), result)
    }

    @Test
    fun manualCheckRequestsThePendingOrderOnce() = runTest {
        var calls = 0
        val result = pollPaymentStatus(PaymentCheckMode.MANUAL) {
            calls++
            PaymentResult.Success(PaymentOrderStatus.PENDING)
        }
        assertEquals(1, calls)
        assertEquals(0L, testScheduler.currentTime)
        assertEquals(PaymentResult.Success(PaymentOrderStatus.PENDING), result)
    }

    @Test
    fun resumeTimeoutWithoutAResponseReturnsNetworkError() = runTest {
        val result = pollPaymentStatus(PaymentCheckMode.RESUME) { awaitCancellation() }
        assertEquals(10_000L, testScheduler.currentTime)
        assertEquals(PaymentResult.Failure(PaymentError.NETWORK), result)
    }

    @Test
    fun pollsImmediatelyAndStopsAfterPaid() = runTest {
        val calls = mutableListOf<Long>()
        val result = pollPaymentStatus(PaymentCheckMode.RESUME) {
            calls += testScheduler.currentTime
            PaymentResult.Success(if (calls.size == 2) PaymentOrderStatus.PAID else PaymentOrderStatus.PENDING)
        }
        assertEquals(listOf(0L, 2_000L), calls)
        assertEquals(PaymentResult.Success(PaymentOrderStatus.PAID), result)
    }

    @Test
    fun deepLinkLeavesOrderPendingAfterThirtySeconds() = runTest {
        val calls = mutableListOf<Long>()
        val result = pollPaymentStatus(PaymentCheckMode.DEEP_LINK) {
            calls += testScheduler.currentTime
            PaymentResult.Success(PaymentOrderStatus.PENDING)
        }
        assertEquals((0L until 30_000L step 2_000).toList(), calls)
        assertEquals(30_000L, testScheduler.currentTime)
        assertEquals(PaymentResult.Success(PaymentOrderStatus.PENDING), result)
    }

    @Test
    fun stopsOnFailedAfterPending() = runTest {
        assertStopsAfterPending(PaymentResult.Success(PaymentOrderStatus.FAILED))
    }

    @Test
    fun stopsOnNetworkErrorAfterPending() = runTest {
        assertStopsAfterPending(PaymentResult.Failure(PaymentError.NETWORK))
    }

    private suspend fun assertStopsAfterPending(expected: PaymentResult<PaymentOrderStatus>) {
        var calls = 0
        val result = pollPaymentStatus(PaymentCheckMode.RESUME) {
            calls++
            if (calls == 1) PaymentResult.Success(PaymentOrderStatus.PENDING) else expected
        }
        assertEquals(expected, result)
        assertEquals(2, calls)
    }

    @Test
    fun cancellingTheScreenCancelsAnActiveCheck() = runTest {
        var cancelled = false
        val job = launch {
            pollPaymentStatus(PaymentCheckMode.RESUME) {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            }
        }
        runCurrent()
        job.cancelAndJoin()
        assertTrue(cancelled)
    }
}
