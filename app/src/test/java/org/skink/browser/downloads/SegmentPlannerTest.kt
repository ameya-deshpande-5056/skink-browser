package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentPlannerTest {

    @Test
    fun planInitialSegments_alignsTo4KiB() {
        val segs = SegmentPlanner.planInitialSegments(1024L * 1024L, 8)
        assertEquals(8, segs.size)
        for (i in 0 until segs.size - 1) {
            val len = segs[i].end - segs[i].start + 1
            assertEquals(0L, len % SegmentPlanner.PAGE_ALIGN)
        }
        assertEquals(1024L * 1024L - 1, segs.last().end)
    }

    @Test
    fun dynamicSplit_andTwoPhaseClaimCommit_completeWithoutOverlap() {
        val planner = SegmentPlanner(totalSize = 512L * 1024L, minSplitBytes = 64L * 1024L)
        val a1 = planner.assign(1, nowMs = 0L)!!
        assertEquals(0L, a1.from)
        assertEquals(512L * 1024L, a1.to)

        val claim1 = planner.claim(1, 0L, 4096L)
        assertFalse(claim1.lost)
        assertTrue(planner.commit(1, 0L, 4096L))

        val a2 = planner.assign(2, nowMs = 100L)
        assertNotNull(a2)
        assertTrue(a2!!.wasSplit)
        assertEquals(0L, a2.from % SegmentPlanner.PAGE_ALIGN)

        val saved = planner.save()
        val resumed = SegmentPlanner.resume(512L * 1024L, 64L * 1024L, saved)
        assertNotNull(resumed)
        assertEquals(4096L, resumed!!.downloadedBytes())
    }

    @Test
    fun stalledWorker_isPreemptedAfterTimeout() {
        val planner = SegmentPlanner(totalSize = 100_000L, minSplitBytes = 64_000L, initialPreemptAfterMs = 1500L)
        val a1 = planner.assign(1, nowMs = 0L)!!
        assertNull(a1.preemptedWorker)
        val a2 = planner.assign(2, nowMs = 2000L)!!
        assertEquals(1, a2.preemptedWorker)
    }
}
