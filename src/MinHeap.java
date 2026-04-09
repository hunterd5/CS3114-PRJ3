import java.nio.*;

/**
 * A min-heap of fixed-size 8-byte records stored in a ByteBuffer.
 * The heap is maintained such that the record with the smallest
 * key is always at index 0. Supports buildHeap and extractMin
 * operations for use during the run-building phase of external sort.
 *
 * @author Hunter Dillon, Katelyn Cao
 * @version Spring 2026
 */
public class MinHeap {

    /** ByteBuffer view of the memory pool region used by this heap. */
    private ByteBuffer buf;

    /** Current number of valid records in the heap. */
    private int size;

    /**
     * Constructs a MinHeap backed by the given ByteBuffer.
     *
     * @param b
     *            ByteBuffer wrapping the heap region of the pool
     * @param s
     *            initial number of records in the heap
     */
    public MinHeap(ByteBuffer b, int s) {
        // store the buffer reference for all heap operations
        buf = b;

        // initialize heap size to the number of records provided
        size = s;
    }


    /**
     * Converts a heap index to its corresponding byte offset
     * within the backing ByteBuffer.
     *
     * @param index
     *            the zero-based heap index
     * @return the byte offset of that record in buf
     */
    private int toOffset(int index) {
        // each record occupies RECORD_BYTES bytes
        return index * Record.RECORD_BYTES;
    }


    /**
     * Returns the current number of records in the heap.
     *
     * @return the heap size
     */
    public int getSize() {
        // return the tracked size field
        return size;
    }


    /**
     * Sifts the record at heap index i downward to restore
     * the min-heap property. Recursively swaps with the
     * smaller child until the heap is valid.
     *
     * @param i
     *            the heap index of the record to sift down
     */
    private void siftDown(int i) {
        // compute heap indices of left and right children
        int left = 2 * i + 1;
        int right = 2 * i + 2;

        // assume the current node is the smallest
        int smallest = i;

        // check if left child exists and is smaller than current smallest
        if (left < size && Record.compare(buf, toOffset(left), toOffset(
            smallest)) < 0) {
            smallest = left;
        }

        // check if right child exists and is smaller than current smallest
        if (right < size && Record.compare(buf, toOffset(right), toOffset(
            smallest)) < 0) {
            smallest = right;
        }

        // if a child is smaller, swap and continue sifting down
        if (smallest != i) {
            // swap current node with the smallest child
            Record.swap(buf, toOffset(i), toOffset(smallest));

            // recursively sift down from the swapped child position
            siftDown(smallest);
        }
    }


    /**
     * Builds a valid min-heap from the unordered records
     * currently in the buffer. Uses the standard bottom-up
     * heapify algorithm starting from the last internal node.
     */
    public void buildHeap() {
        // last internal node index (parent of last leaf)
        int lastInternal = (size / 2) - 1;

        // sift down each internal node from bottom to top
        for (int i = lastInternal; i >= 0; i--) {
            this.siftDown(i);
        }
    }


    /**
     * Removes and returns the byte offset of the minimum record.
     * The minimum (root) is swapped to the end of the heap,
     * the heap size is decremented, and the new root is sifted
     * down to restore the heap property.
     *
     * @return the byte offset of the extracted minimum record,
     *         which now sits just past the end of the active heap
     */
    public int extractMin() {
        // swap the root (minimum) with the last element in the heap
        Record.swap(buf, 0, toOffset(size - 1));

        // shrink the heap to exclude the just-extracted minimum
        size--;

        // restore heap property by sifting down the new root
        if (size > 0) {
            siftDown(0);
        }

        // the extracted minimum now sits at toOffset(size)
        return toOffset(size);
    }
}
