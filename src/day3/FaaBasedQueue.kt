package day3

import day2.*
import java.util.concurrent.atomic.*

class FAABasedQueue<E> : Queue<E> {
    private val head: AtomicReference<Segment>
    private val tail: AtomicReference<Segment>
    private val enqIdx = AtomicLong(0)
    private val deqIdx = AtomicLong(0)

    init {
        val first = Segment(0)
        head = AtomicReference(first)
        tail = AtomicReference(first)
    }

    override fun enqueue(element: E) {
        while (true) {
            // read tail before FAA so the segment we need is never behind it
            val curTail = tail.get()
            val i = enqIdx.getAndIncrement()
            val s = findSegment(curTail, i / SEGMENT_SIZE)
            moveTailForward(s)
            if (s.cells.compareAndSet((i % SEGMENT_SIZE).toInt(), null, element)) return
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun dequeue(): E? {
        while (true) {
            if (deqIdx.get() >= enqIdx.get()) return null
            val curHead = head.get()
            val i = deqIdx.getAndIncrement()
            val s = findSegment(curHead, i / SEGMENT_SIZE)
            moveHeadForward(s)
            val j = (i % SEGMENT_SIZE).toInt()
            // enqueuer hasn't come yet, break the cell so it goes to another one
            if (s.cells.compareAndSet(j, null, POISONED)) continue
            val element = s.cells.get(j) as E
            s.cells.set(j, POISONED)
            return element
        }
    }

    private fun findSegment(start: Segment, id: Long): Segment {
        var cur = start
        while (cur.id < id) {
            val next = cur.next.get()
            if (next != null) {
                cur = next
            } else {
                val s = Segment(cur.id + 1)
                if (cur.next.compareAndSet(null, s)) cur = s
            }
        }
        return cur
    }

    private fun moveTailForward(s: Segment) {
        while (true) {
            val cur = tail.get()
            if (cur.id >= s.id || tail.compareAndSet(cur, s)) return
        }
    }

    private fun moveHeadForward(s: Segment) {
        while (true) {
            val cur = head.get()
            if (cur.id >= s.id || head.compareAndSet(cur, s)) return
        }
    }
}

private class Segment(val id: Long) {
    val next = AtomicReference<Segment?>(null)
    val cells = AtomicReferenceArray<Any?>(SEGMENT_SIZE)
}

private val POISONED = Any()

// DO NOT CHANGE THIS CONSTANT
private const val SEGMENT_SIZE = 2
