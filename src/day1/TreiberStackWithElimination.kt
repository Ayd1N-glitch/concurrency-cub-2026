package day1

import java.util.concurrent.*
import java.util.concurrent.atomic.*

open class TreiberStackWithElimination<E> : Stack<E> {
    private val stack = TreiberStack<E>()

    private val eliminationArray = AtomicReferenceArray<Any?>(ELIMINATION_ARRAY_SIZE)

    override fun push(element: E) {
        if (tryPushElimination(element)) return
        stack.push(element)
    }

    protected open fun tryPushElimination(element: E): Boolean {
        if (element == null) return false // null is the empty state
        val i = randomCellIndex()
        if (!eliminationArray.compareAndSet(i, CELL_STATE_EMPTY, element)) return false
        repeat(ELIMINATION_WAIT_CYCLES) {
            if (eliminationArray.get(i) === CELL_STATE_RETRIEVED) {
                eliminationArray.set(i, CELL_STATE_EMPTY)
                return true
            }
        }
        if (eliminationArray.compareAndSet(i, element, CELL_STATE_EMPTY)) return false
        // someone took it in the meantime
        eliminationArray.set(i, CELL_STATE_EMPTY)
        return true
    }

    override fun pop(): E? = tryPopElimination() ?: stack.pop()

    @Suppress("UNCHECKED_CAST")
    private fun tryPopElimination(): E? {
        val i = randomCellIndex()
        val value = eliminationArray.get(i)
        if (value === CELL_STATE_EMPTY || value === CELL_STATE_RETRIEVED) return null
        return if (eliminationArray.compareAndSet(i, value, CELL_STATE_RETRIEVED)) value as E else null
    }

    private fun randomCellIndex(): Int =
        ThreadLocalRandom.current().nextInt(eliminationArray.length())

    companion object {
        private const val ELIMINATION_ARRAY_SIZE = 2 // Do not change!
        private const val ELIMINATION_WAIT_CYCLES = 1 // Do not change!

        // Initially, all cells are in EMPTY state.
        private val CELL_STATE_EMPTY = null

        // `tryPopElimination()` moves the cell state
        // to `RETRIEVED` if the cell contains element.
        private val CELL_STATE_RETRIEVED = Any()
    }
}
