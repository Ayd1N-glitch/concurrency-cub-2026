@file:Suppress("DuplicatedCode", "UNCHECKED_CAST")

package day5

import day5.AtomicArrayWithCAS2.Status.*
import java.util.concurrent.atomic.*

// This implementation never stores `null` values.
class AtomicArrayWithCAS2<E : Any>(size: Int, initialValue: E) {
    private val array = AtomicReferenceArray<Any?>(size)

    init {
        // Fill array with the initial value.
        for (i in 0 until size) {
            array[i] = initialValue
        }
    }

    fun get(index: Int): E? = when (val value = array[index]) {
        is AtomicArrayWithCAS2<*>.CAS2Descriptor -> value.valueAt(index)
        is AtomicArrayWithCAS2<*>.DCSSDescriptor -> value.expected
        else -> value
    } as E?

    fun cas2(
        index1: Int, expected1: E?, update1: E?,
        index2: Int, expected2: E?, update2: E?
    ): Boolean {
        require(index1 != index2) { "The indices should be different" }
        // smaller index goes first, so helpers can't get into a cycle
        val descriptor = if (index1 < index2) {
            CAS2Descriptor(index1, expected1, update1, index2, expected2, update2)
        } else {
            CAS2Descriptor(index2, expected2, update2, index1, expected1, update1)
        }
        descriptor.applyOperation()
        return descriptor.status.get() === SUCCESS
    }

    private inner class CAS2Descriptor(
        val index1: Int, val expected1: E?, val update1: E?,
        val index2: Int, val expected2: E?, val update2: E?
    ) {
        val status = AtomicReference(UNDECIDED)

        fun applyOperation() {
            val installed = install(index1, expected1) && install(index2, expected2)
            status.compareAndSet(UNDECIDED, if (installed) SUCCESS else FAILED)
            updateCells()
        }

        private fun install(index: Int, expected: E?): Boolean {
            while (true) {
                if (status.get() !== UNDECIDED) return false
                val value = array[index]
                when {
                    value === this -> return true
                    value is AtomicArrayWithCAS2<*>.DCSSDescriptor -> value.complete()
                    value is AtomicArrayWithCAS2<*>.CAS2Descriptor -> value.applyOperation()
                    value != expected -> return false
                    else -> {
                        // not a plain CAS: a late helper could put the descriptor back
                        // after we're done if the cell gets the old value again (ABA)
                        val dcss = DCSSDescriptor(index, value, this)
                        if (array.compareAndSet(index, value, dcss)) dcss.complete()
                    }
                }
            }
        }

        private fun updateCells() {
            val success = status.get() === SUCCESS
            array.compareAndSet(index1, this, if (success) update1 else expected1)
            array.compareAndSet(index2, this, if (success) update2 else expected2)
        }

        fun valueAt(index: Int): E? {
            val success = status.get() === SUCCESS
            return when (index) {
                index1 -> if (success) update1 else expected1
                index2 -> if (success) update2 else expected2
                else -> error("Unexpected index: $index")
            }
        }
    }

    // puts the descriptor into the cell only if it's still UNDECIDED
    private inner class DCSSDescriptor(
        val index: Int,
        val expected: Any?,
        val descriptor: CAS2Descriptor
    ) {
        fun complete() {
            val update = if (descriptor.status.get() === UNDECIDED) descriptor else expected
            array.compareAndSet(index, this, update)
        }
    }

    private enum class Status {
        UNDECIDED, SUCCESS, FAILED
    }
}
