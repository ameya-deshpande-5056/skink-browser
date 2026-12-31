package org.skink.browser.downloads

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Exact Kotlin parity port of qtIDM's SegmentPlanner:
 * 4 KiB page-aligned initial segments, two-phase claim/commit locking,
 * dynamic range splitting, and EWMA TTFB-guided preemption of stalled pending workers.
 */
class SegmentPlanner(
    val totalSize: Long,
    val minSplitBytes: Long = DEFAULT_MIN_SPLIT,
    initialPreemptAfterMs: Long = DEFAULT_PREEMPT_AFTER_MS,
    private val dynamicSegmentationEnabled: Boolean = true
) {
    data class PlannedSegment(
        val start: Long,
        var cursor: Long,
        var reserved: Long,
        var end: Long,
        var worker: Int? = null,
        var receiving: Boolean = false,
        var assignedAtMs: Long = 0L,
        var speedBytesPerSec: Double = 0.0
    ) {
        val unclaimed: Long get() = end - reserved
        val committed: Long get() = cursor - start
        val isComplete: Boolean get() = cursor == end
    }

    data class SavedSegmentRange(
        val start: Long,
        val cursor: Long,
        val end: Long
    )

    data class Assignment(
        val segmentIndex: Int,
        val from: Long,
        val to: Long,
        val alreadyWritten: Long,
        val preemptedWorker: Int? = null,
        val wasSplit: Boolean = false,
        val splitSourceIndex: Int = -1
    )

    data class ClaimResult(
        val lost: Boolean = false,
        val granted: Long = 0,
        val reachedBoundary: Boolean = false
    )

    var preemptAfterMs: Long = max(0L, initialPreemptAfterMs)
        private set
    private var ewmaTtfbMs: Double = 0.0
    private var hasTtfbSample: Boolean = false
    private val _segments = mutableListOf<PlannedSegment>()
    val segments: List<PlannedSegment> get() = _segments

    init {
        if (totalSize > 0) {
            _segments.add(PlannedSegment(start = 0L, cursor = 0L, reserved = 0L, end = totalSize))
        }
    }

    fun recordTtfbSample(ttfbMs: Long, minPreemptMs: Long = 1500L, maxPreemptMs: Long = 10_000L) {
        if (ttfbMs <= 0) return
        val sample = ttfbMs.toDouble()
        ewmaTtfbMs = if (!hasTtfbSample) sample else 0.25 * sample + 0.75 * ewmaTtfbMs
        hasTtfbSample = true
        val adaptive = (ewmaTtfbMs * 3.0).roundToLong()
        preemptAfterMs = adaptive.coerceIn(minPreemptMs, maxPreemptMs)
    }

    fun save(): List<SavedSegmentRange> =
        _segments.map { SavedSegmentRange(it.start, it.cursor, it.end) }

    fun downloadedBytes(): Long = _segments.sumOf { it.committed }

    fun isComplete(): Boolean = totalSize > 0 && _segments.all { it.isComplete }

    fun activeWorkers(): Int = _segments.count { it.worker != null }

    fun receivingWorkers(): Int = _segments.count { it.worker != null && it.receiving }

    @Synchronized
    fun assign(worker: Int, afterEnd: Long? = null, nowMs: Long = 0L): Assignment? {
        val existingIdx = findWorkerSegment(worker)
        if (existingIdx >= 0) {
            release(worker)
        }

        // 1. Prefer an unassigned, incomplete segment (optionally nearest after `afterEnd`)
        val unassignedIndices = _segments.indices.filter { idx ->
            val seg = _segments[idx]
            seg.worker == null && !seg.isComplete
        }
        if (unassignedIndices.isNotEmpty()) {
            val chosenIdx = if (afterEnd != null) {
                unassignedIndices.firstOrNull { _segments[it].start >= afterEnd } ?: unassignedIndices.first()
            } else {
                unassignedIndices.first()
            }
            return giveSegment(chosenIdx, worker, null, nowMs)
        }

        // 2. Preempt a stalled non-receiving worker if past preemptAfterMs
        val stalledIdx = _segments.indices.firstOrNull { idx ->
            val seg = _segments[idx]
            seg.worker != null && !seg.receiving && !seg.isComplete &&
                (nowMs - seg.assignedAtMs) >= preemptAfterMs
        }
        if (stalledIdx != null) {
            val prevWorker = _segments[stalledIdx].worker
            return giveSegment(stalledIdx, worker, prevWorker, nowMs)
        }

        // 3. Dynamically split the active segment with the largest unclaimed tail
        if (!dynamicSegmentationEnabled) return null
        var bestSplitIdx = -1
        var bestSplitPoint = -1L
        var bestUnclaimed = -1L
        for (idx in _segments.indices) {
            val seg = _segments[idx]
            if (seg.isComplete) continue
            val sp = computeAlignedSplitPoint(seg.reserved, seg.end, minSplitBytes, PAGE_ALIGN) ?: continue
            val tail = seg.end - sp
            if (tail > bestUnclaimed) {
                bestUnclaimed = tail
                bestSplitIdx = idx
                bestSplitPoint = sp
            }
        }
        if (bestSplitIdx >= 0) {
            val source = _segments[bestSplitIdx]
            val originalEnd = source.end
            source.end = bestSplitPoint
            val newSeg = PlannedSegment(
                start = bestSplitPoint,
                cursor = bestSplitPoint,
                reserved = bestSplitPoint,
                end = originalEnd,
                worker = worker,
                receiving = false,
                assignedAtMs = nowMs
            )
            _segments.add(bestSplitIdx + 1, newSeg)
            return Assignment(
                segmentIndex = bestSplitIdx + 1,
                from = bestSplitPoint,
                to = originalEnd,
                alreadyWritten = 0L,
                wasSplit = true,
                splitSourceIndex = bestSplitIdx
            )
        }

        return null
    }

    @Synchronized
    fun claim(worker: Int, pos: Long, len: Long): ClaimResult {
        val idx = findWorkerSegment(worker)
        if (idx < 0) return ClaimResult(lost = true)
        val seg = _segments[idx]
        if (pos < seg.cursor || pos > seg.end) return ClaimResult(lost = true)
        val available = seg.end - pos
        if (available <= 0) return ClaimResult(granted = 0, reachedBoundary = true)
        val granted = min(len, available)
        seg.reserved = max(seg.reserved, pos + granted)
        seg.receiving = true
        return ClaimResult(lost = false, granted = granted, reachedBoundary = (pos + granted) >= seg.end)
    }

    @Synchronized
    fun commit(worker: Int, pos: Long, len: Long): Boolean {
        val idx = findWorkerSegment(worker)
        if (idx < 0) return false
        val seg = _segments[idx]
        if (pos < seg.start || pos + len > seg.end) return false
        seg.cursor = max(seg.cursor, pos + len)
        seg.reserved = max(seg.reserved, seg.cursor)
        return true
    }

    @Synchronized
    fun abortClaim(worker: Int, pos: Long, len: Long): Boolean {
        val idx = findWorkerSegment(worker)
        if (idx < 0) return false
        val seg = _segments[idx]
        if (seg.reserved == pos + len) {
            seg.reserved = max(seg.cursor, pos)
        }
        return true
    }

    @Synchronized
    fun release(worker: Int) {
        val idx = findWorkerSegment(worker)
        if (idx >= 0) {
            val seg = _segments[idx]
            seg.worker = null
            seg.receiving = false
            seg.reserved = seg.cursor
        }
    }

    @Synchronized
    fun updateWorkerSpeed(worker: Int, speedBytesPerSec: Double) {
        val idx = findWorkerSegment(worker)
        if (idx >= 0) {
            _segments[idx].speedBytesPerSec = speedBytesPerSec
        }
    }

    private fun giveSegment(index: Int, worker: Int, preempted: Int?, nowMs: Long): Assignment {
        val seg = _segments[index]
        seg.worker = worker
        seg.receiving = false
        seg.assignedAtMs = nowMs
        seg.reserved = seg.cursor
        return Assignment(
            segmentIndex = index,
            from = seg.cursor,
            to = seg.end,
            alreadyWritten = seg.committed,
            preemptedWorker = preempted
        )
    }

    private fun findWorkerSegment(worker: Int): Int = _segments.indexOfFirst { it.worker == worker }

    companion object {
        const val PAGE_ALIGN = 4096L
        const val DEFAULT_MIN_SPLIT = 64L * 1024L
        const val DEFAULT_PREEMPT_AFTER_MS = 1500L

        fun planInitialSegments(totalSize: Long, segmentCount: Int, alignment: Long = PAGE_ALIGN): List<SegmentInfo> {
            if (totalSize <= 0) return emptyList()
            val count = segmentCount.coerceIn(1, 32)
            if (count == 1 || totalSize < alignment * 2) {
                return listOf(SegmentInfo(0, 0L, totalSize - 1, 0L, 0L, DownloadStatus.QUEUED))
            }
            val result = mutableListOf<SegmentInfo>()
            var offset = 0L
            for (i in 0 until count) {
                if (offset >= totalSize) break
                val remaining = totalSize - offset
                val rawChunk = remaining / (count - i)
                val alignedChunk = if (i == count - 1) {
                    remaining
                } else {
                    val rounded = ((rawChunk + alignment - 1) / alignment) * alignment
                    min(rounded, remaining)
                }
                val end = offset + alignedChunk - 1
                result.add(SegmentInfo(i, offset, end, 0L, 0L, DownloadStatus.QUEUED))
                offset = end + 1
            }
            return result
        }

        fun computeAlignedSplitPoint(
            reservedPos: Long,
            exclusiveEnd: Long,
            minSplitBytes: Long,
            alignment: Long = PAGE_ALIGN
        ): Long? {
            val remaining = exclusiveEnd - reservedPos
            if (remaining < minSplitBytes * 2) return null
            val mid = reservedPos + remaining / 2
            val aligned = ((mid + alignment - 1) / alignment) * alignment
            if (aligned <= reservedPos || aligned >= exclusiveEnd) return null
            if ((aligned - reservedPos) < minSplitBytes || (exclusiveEnd - aligned) < minSplitBytes) return null
            return aligned
        }

        fun resume(
            totalSize: Long,
            minSplitBytes: Long,
            saved: List<SavedSegmentRange>,
            preemptAfterMs: Long = DEFAULT_PREEMPT_AFTER_MS
        ): SegmentPlanner? {
            if (totalSize <= 0 || saved.isEmpty()) return null
            val sorted = saved.sortedBy { it.start }
            var expectedStart = 0L
            for (r in sorted) {
                if (r.start != expectedStart || r.cursor < r.start || r.cursor > r.end || r.end > totalSize) {
                    return null
                }
                expectedStart = r.end
            }
            if (expectedStart != totalSize) return null
            return SegmentPlanner(totalSize, minSplitBytes, preemptAfterMs).apply {
                _segments.clear()
                sorted.forEach { r ->
                    _segments.add(PlannedSegment(r.start, r.cursor, r.cursor, r.end))
                }
            }
        }
    }
}
