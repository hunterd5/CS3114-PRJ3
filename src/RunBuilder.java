import java.nio.*;
import java.io.*;

/**
 * Reads an input file and produces a series of sorted runs written
 * to a temporary file. Each run is created by loading a chunk of
 * the input into a heap, sorting it, and streaming the sorted
 * records through an output buffer to the temp file.
 *
 * @author Hunter Dillon, Katelyn Cao
 * @version Spring 2026
 */
public class RunBuilder {

    /** Total working memory available in bytes. */
    private static final int MEM_BYTES = 50000;

    /**
     * Size of the output buffer in bytes. Must be a multiple of
     * RECORD_BYTES. Smaller values mean more frequent flushes.
     */
    private static final int OUT_BYTES = 4096;

    /**
     * Size of the heap region in bytes. Computed as the remaining
     * memory after reserving space for the output buffer.
     */
    private static final int HEAP_BYTES = MEM_BYTES - OUT_BYTES;

    /** Maximum number of runs that could ever be produced. */
    private int maxRuns;

    /** The shared working memory pool byte array. */
    private byte[] pool;

    /** ByteBuffer view of the heap region within the pool. */
    private ByteBuffer heapBuf;

    /** ByteBuffer view of the output buffer region within the pool. */
    private ByteBuffer outBuf;

    /** Byte offset in the temp file where each run begins. */
    private long[] runStarts;

    /** Number of records contained in each run. */
    private int[] runLengths;

    /** Number of runs produced so far. */
    private int runCount;

    /**
     * Constructs a RunBuilder using the provided memory pool.
     *
     * @param workingMem
     *            the shared byte array used as working memory
     * @param fileSize
     *            the total size of the input file in bytes,
     *            used to size the runStarts and runLengths arrays
     */
    public RunBuilder(byte[] workingMem, long fileSize) {
        // compute an upper bound on the number of runs possible
        maxRuns = (int)(fileSize / HEAP_BYTES) + 1;

        // allocate arrays to track each run's position and length
        runStarts = new long[maxRuns];
        runLengths = new int[maxRuns];

        // store a reference to the shared memory pool
        pool = workingMem;

        // map the heap region to the first HEAP_BYTES of the pool
        heapBuf = ByteBuffer.wrap(pool, 0, HEAP_BYTES);

        // map the output buffer to the bytes after the heap region
        outBuf = ByteBuffer.wrap(pool, HEAP_BYTES, OUT_BYTES);

        // no runs have been produced yet
        runCount = 0;
    }


    /**
     * Reads the entire input file in HEAP_BYTES-sized chunks,
     * sorts each chunk using a min-heap, and writes the sorted
     * records to tempFile in run order.
     *
     * @param inputFile
     *            the RandomAccessFile to read unsorted data from
     * @param tempFile
     *            the RandomAccessFile to write sorted runs into
     * @return the total number of runs written to tempFile
     * @throws IOException
     *             if any file read or write operation fails
     */
    public int buildRuns(RandomAccessFile inputFile, RandomAccessFile tempFile)
        throws IOException {

        // total number of bytes in the input file
        long fileSize = inputFile.length();

        // byte offset of the next chunk to read from inputFile
        long currentPos = 0;

        // byte offset of the next write position in tempFile
        long tempPos = 0;

        // max number of records that fit in the output buffer
        int tempRecordCapacity = OUT_BYTES / Record.RECORD_BYTES;

        // process the input file one heap-sized chunk at a time
        while (currentPos < fileSize) {

            // bytes remaining in the input file from currentPos
            long remaining = fileSize - currentPos;

            // read at most HEAP_BYTES, or whatever remains
            int bytesToRead = (int)Math.min(HEAP_BYTES, remaining);

            // number of complete records in this chunk
            int recsToSort = bytesToRead / Record.RECORD_BYTES;

            // record the temp file position where this run starts
            long runStart = tempPos;

            // move to the correct position in the input file
            inputFile.seek(currentPos);

            // load the chunk directly into the pool (heap region)
            inputFile.read(pool, 0, bytesToRead);

            // create a min-heap over the loaded records
            MinHeap heap = new MinHeap(heapBuf, recsToSort);

            // rearrange records in pool to satisfy heap property
            heap.buildHeap();

            // tracks how many records are currently in the output buffer
            int outPos = 0;

            // extract records from the heap in ascending key order
            while (heap.getSize() > 0) {

                // get pool offset of the minimum record after extraction
                int srcOffset = heap.extractMin();

                // copy the minimum record into the output buffer
                outBuf.put(pool, srcOffset, Record.RECORD_BYTES);

                // one more record is now in the output buffer
                outPos++;

                // flush the output buffer to tempFile when it is full
                if (outPos == tempRecordCapacity) {

                    // seek to the current write position in tempFile
                    tempFile.seek(tempPos);

                    // write the full output buffer to tempFile
                    tempFile.write(pool, HEAP_BYTES, OUT_BYTES);

                    // advance the tempFile write position
                    tempPos += OUT_BYTES;

                    // reset record count in output buffer
                    outPos = 0;

                    // re-wrap outBuf to reset its internal position
                    outBuf = ByteBuffer.wrap(pool, HEAP_BYTES, OUT_BYTES);
                }
            }

            // flush any remaining records that did not fill the buffer
            if (outPos > 0) {

                // seek to the current write position in tempFile
                tempFile.seek(tempPos);

                // write only the filled portion of the output buffer
                tempFile.write(pool, HEAP_BYTES, outPos * Record.RECORD_BYTES);

                // advance tempFile position by the bytes just written
                tempPos += outPos * Record.RECORD_BYTES;

                // reset the output buffer record count
                outPos = 0;

                // re-wrap outBuf to reset its internal position
                outBuf = ByteBuffer.wrap(pool, HEAP_BYTES, OUT_BYTES);
            }

            // record the starting byte offset of this run in tempFile
            runStarts[runCount] = runStart;

            // record how many records are in this run
            runLengths[runCount] = recsToSort;

            // advance past the bytes we just read from inputFile
            currentPos += bytesToRead;

            // increment the total run count
            runCount++;
        }

        // return total number of runs written to tempFile
        return runCount;
    }


    /**
     * Returns the array of byte offsets in the temp file where
     * each run begins.
     *
     * @return array of run start positions in bytes
     */
    public long[] getRunStarts() {
        return runStarts;
    }


    /**
     * Returns the array containing the number of records in each run.
     *
     * @return array of run lengths in records
     */
    public int[] getRunLengths() {
        return runLengths;
    }
}
