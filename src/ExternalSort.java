//import java.nio.*;
//import java.io.*;
//import java.io.File;
//
///**
// * Implements an external sort algorithm on a binary file of 8-byte
// * records. Phase 1 uses a min-heap to produce sorted runs written
// * to a temporary file. Phase 2 performs a multi-pass multiway merge
// * to combine runs until the file is fully sorted in place.
// *
// * @author Hunter Dillon, Katelyn Cao
// * @version Spring 2026
// */
//public class ExternalSort {
//
//    /** Total working memory pool size in bytes. */
//    private static final int MEMBYTES = 50000;
//
//    /** Size of the output buffer used during the merge phase. */
//    private static final int OUT_BYTES = 20000;
//
//    /**
//     * Minimum number of bytes allocated per run buffer during merge.
//     * Larger values reduce refill frequency but limit run parallelism.
//     */
//    private static final int MIN_BUF = 4096;
//
//    /**
//     * Maximum number of runs that can be merged simultaneously
//     * in one pass, given MIN_BUF bytes reserved per run buffer
//     * and OUT_BYTES reserved for the output buffer.
//     */
//    private static final int MAX_RUNS_PER_PASS = (MEMBYTES - OUT_BYTES)
//        / MIN_BUF;
//
//    /**
//     * Sorts the binary file at theFileName in place using external
//     * sort. First builds sorted runs via heapsort, then merges them
//     * using a multi-pass multiway merge strategy.
//     *
//     * @param theFileName
//     *            path to the binary file to be sorted
//     * @throws IOException
//     *             if any file operation fails
//     */
//    public static void sort(String theFileName) throws IOException {
//
//        // open the input file for reading and writing in place
//        RandomAccessFile theFile = new RandomAccessFile(theFileName, "rw");
//
//        // create a temporary file to hold the initial sorted runs
//        RandomAccessFile tempFile = new RandomAccessFile("temp.bin", "rw");
//
//        // ensure temp.bin starts empty
//        tempFile.setLength(0);
//
//        // allocate the working memory pool shared across all phases
//        byte[] pool = new byte[MEMBYTES];
//
//        // phase 1: build sorted runs from theFile into tempFile
//        RunBuilder rb = new RunBuilder(pool, theFile.length());
//
//        // get the total number of sorted runs produced
//        int runCount = rb.buildRuns(theFile, tempFile);
//
//        // retrieve the byte offset in tempFile where each run starts
//        long[] runStarts = rb.getRunStarts();
//
//        // retrieve the number of records contained in each run
//        int[] runLengths = rb.getRunLengths();
//
//        // special case: if only one run, copy it directly back
//        if (runCount == 1) {
//
//            // seek to the beginning of the temp file
//            tempFile.seek(0);
//
//            // seek to the beginning of the input file
//            theFile.seek(0);
//
//            // number of bytes read in each iteration
//            int bytesRead;
//
//            // copy the single sorted run back to theFile in chunks
//            while ((bytesRead = tempFile.read(pool, 0, MEMBYTES)) > 0) {
//                theFile.write(pool, 0, bytesRead);
//            }
//
//            // close both files and remove the temp file
//            theFile.close();
//            tempFile.close();
//            new File("temp.bin").delete();
//            return;
//        }
//
//        // phase 2: multi-pass merge
//        // srcFile holds the runs to be merged in the current pass
//        RandomAccessFile srcFile = tempFile;
//
//        // dstFile receives the merged runs for the current pass
//        RandomAccessFile dstFile = new RandomAccessFile("temp2.bin", "rw");
//
//        // ensure temp2.bin starts empty
//        dstFile.setLength(0);
//
//        // keep merging passes until runs fit in one final merge
//        while (runCount > MAX_RUNS_PER_PASS) {
//
//            // count of merged runs produced in this pass
//            int newRunCount = 0;
//
//            // byte offsets of the new merged runs in dstFile
//            long[] newRunStarts = new long[(runCount / MAX_RUNS_PER_PASS) + 2];
//
//            // record counts of the new merged runs
//            int[] newRunLengths = new int[(runCount / MAX_RUNS_PER_PASS) + 2];
//
//            // current write position in dstFile
//            long dstPos = 0;
//
//            // index into runStarts/runLengths for the current group
//            int runIdx = 0;
//
//            // process all runs in groups of MAX_RUNS_PER_PASS
//            while (runIdx < runCount) {
//
//                // number of runs in this merge group
//                int groupSize = Math.min(MAX_RUNS_PER_PASS, runCount - runIdx);
//
//                // start offsets for this group's runs in srcFile
//                long[] gStarts = new long[groupSize];
//
//                // record counts for this group's runs
//                int[] gLengths = new int[groupSize];
//
//                // copy this group's metadata from the master arrays
//                for (int i = 0; i < groupSize; i++) {
//                    gStarts[i] = runStarts[runIdx + i];
//                    gLengths[i] = runLengths[runIdx + i];
//                }
//
//                // merge this group from srcFile into dstFile
//                long bytesWritten = mergeRuns(pool, srcFile, dstFile, dstPos,
//                    gStarts, gLengths, groupSize);
//
//                // record starting position of the new merged run
//                newRunStarts[newRunCount] = dstPos;
//
//                // sum the record counts from all runs in this group
//                int totalRecs = 0;
//                for (int i = 0; i < groupSize; i++) {
//                    totalRecs += gLengths[i];
//                }
//
//                // store the merged run's total record count
//                newRunLengths[newRunCount] = totalRecs;
//
//                // one more merged run has been produced
//                newRunCount++;
//
//                // advance dstPos past the bytes just written
//                dstPos += bytesWritten;
//
//                // advance past this group in the source run arrays
//                runIdx += groupSize;
//            }
//
//            // update run metadata to reflect the newly merged runs
//            runCount = newRunCount;
//            runStarts = newRunStarts;
//            runLengths = newRunLengths;
//
//            // swap srcFile and dstFile for the next pass
//            RandomAccessFile tmp = srcFile;
//            srcFile = dstFile;
//            dstFile = tmp;
//
//            // clear dstFile so it is ready to receive the next pass
//            dstFile.setLength(0);
//        }
//
//        // final pass: merge the remaining runs directly into theFile
//        long[] finalStarts = new long[runCount];
//        int[] finalLengths = new int[runCount];
//
//        // copy the remaining run metadata into final arrays
//        for (int i = 0; i < runCount; i++) {
//            finalStarts[i] = runStarts[i];
//            finalLengths[i] = runLengths[i];
//        }
//
//        // merge the final group of runs into theFile starting at 0
//        mergeRuns(pool, srcFile, theFile, 0, finalStarts, finalLengths,
//            runCount);
//
//        // close all open file handles
//        theFile.close();
//        srcFile.close();
//        dstFile.close();
//
//        // remove both temporary files
//        new File("temp.bin").delete();
//        new File("temp2.bin").delete();
//    }
//
//
//    /**
//     * Merges a group of sorted runs from srcFile into dstFile,
//     * starting at dstStart. Uses the working memory pool to buffer
//     * reads from each run and buffer writes to the destination.
//     *
//     * @param pool
//     *            the shared working memory byte array
//     * @param srcFile
//     *            the file containing the sorted input runs
//     * @param dstFile
//     *            the file to write the merged output into
//     * @param dstStart
//     *            byte offset in dstFile to begin writing at
//     * @param runStarts
//     *            byte offsets in srcFile where each run begins
//     * @param runLengths
//     *            number of records in each input run
//     * @param runCount
//     *            number of runs to merge in this call
//     * @return total number of bytes written to dstFile
//     * @throws IOException
//     *             if any file read or write operation fails
//     */
//    private static long mergeRuns(
//        byte[] pool,
//        RandomAccessFile srcFile,
//        RandomAccessFile dstFile,
//        long dstStart,
//        long[] runStarts,
//        int[] runLengths,
//        int runCount)
//        throws IOException {
//
//        // compute bytes allocated to each run's in-memory buffer
//        int perRunBuffer = ((MEMBYTES - OUT_BYTES) / runCount
//            / Record.RECORD_BYTES) * Record.RECORD_BYTES;
//
//        // ByteBuffer wrapping the entire pool for absolute indexing
//        ByteBuffer poolBuf = ByteBuffer.wrap(pool);
//
//        // output buffer mapped to the last OUT_BYTES of the pool
//        ByteBuffer outBuf = ByteBuffer.wrap(pool, MEMBYTES - OUT_BYTES,
//            OUT_BYTES);
//
//        // number of records consumed from each run's in-memory buffer
//        int[] runConsumed = new int[runCount];
//
//        // number of records currently loaded in each run's buffer
//        int[] runLoaded = new int[runCount];
//
//        // current read position in srcFile for each run
//        long[] batchPos = new long[runCount];
//
//        // tracks whether each run has been fully merged
//        boolean[] runDone = new boolean[runCount];
//
//        // perform the initial fill of each run's in-memory buffer
//        for (int i = 0; i < runCount; i++) {
//
//            // byte offset in pool where this run's buffer starts
//            int offset = i * perRunBuffer;
//
//            // initialize srcFile read position to this run's start
//            batchPos[i] = runStarts[i];
//
//            // load at most perRunBuffer bytes, or the full run
//            int bytes2Read = Math.min(perRunBuffer, runLengths[i]
//                * Record.RECORD_BYTES);
//
//            // seek to this run's position in srcFile
//            srcFile.seek(batchPos[i]);
//
//            // read bytes into this run's region of the pool
//            srcFile.read(pool, offset, bytes2Read);
//
//            // record how many records were loaded
//            runLoaded[i] = bytes2Read / Record.RECORD_BYTES;
//
//            // advance srcFile read position past what was loaded
//            batchPos[i] += bytes2Read;
//        }
//
//        // number of runs that have been fully consumed
//        int runsFinished = 0;
//
//        // current write position in dstFile
//        long dstPos = dstStart;
//
//        // number of records currently in the output buffer
//        int outPos = 0;
//
//        // total bytes written to dstFile in this call
//        long bytesWritten = 0;
//
//        // continue until all runs have been fully merged
//        while (runsFinished < runCount) {
//
//            // index of the run with the current minimum front record
//            int minRun = -1;
//
//            // smallest key seen among all active run front records
//            int minKey = Integer.MAX_VALUE;
//
//            // scan all runs to find the one with the minimum key
//            for (int i = 0; i < runCount; i++) {
//
//                // skip runs that have been fully merged
//                if (runDone[i]) {
//                    continue;
//                }
//
//                // skip runs whose buffer is exhausted pending refill
//                if (runConsumed[i] == runLoaded[i]) {
//                    continue;
//                }
//
//                // byte offset in pool of this run's front record
//                int frontOffset = i * perRunBuffer + runConsumed[i]
//                    * Record.RECORD_BYTES;
//
//                // read the key of this run's front record
//                int key = Record.getKey(poolBuf, frontOffset);
//
//                // update minimum if this key is smaller
//                if (key < minKey) {
//                    minKey = key;
//                    minRun = i;
//                }
//            }
//
//            // byte offset in pool of the selected minimum record
//            int srcOffset = minRun * perRunBuffer + runConsumed[minRun]
//                * Record.RECORD_BYTES;
//
//            // copy the minimum record into the output buffer
//            outBuf.put(pool, srcOffset, Record.RECORD_BYTES);
//
//            // one more record has been consumed from this run
//            runConsumed[minRun]++;
//
//            // one more record is now in the output buffer
//            outPos++;
//
//            // flush the output buffer to dstFile when it is full
//            if (outPos == OUT_BYTES / Record.RECORD_BYTES) {
//
//                // seek to the current write position in dstFile
//                dstFile.seek(dstPos);
//
//                // write the full output buffer to dstFile
//                dstFile.write(pool, MEMBYTES - OUT_BYTES, OUT_BYTES);
//
//                // advance dstFile write position
//                dstPos += OUT_BYTES;
//
//                // track total bytes written
//                bytesWritten += OUT_BYTES;
//
//                // re-wrap outBuf to reset its internal position
//                outBuf = ByteBuffer.wrap(pool, MEMBYTES - OUT_BYTES, OUT_BYTES);
//
//                // reset output buffer record count
//                outPos = 0;
//            }
//
//            // check if this run's in-memory buffer is now exhausted
//            if (runConsumed[minRun] == runLoaded[minRun]) {
//
//                // bytes read from this run in srcFile so far
//                long bytesReadSoFar = batchPos[minRun] - runStarts[minRun];
//
//                // total bytes this run occupies in srcFile
//                long totalRunBytes = (long)runLengths[minRun]
//                    * Record.RECORD_BYTES;
//
//                // refill if there is still data remaining in srcFile
//                if (bytesReadSoFar < totalRunBytes) {
//
//                    // read at most perRunBuffer bytes, or what remains
//                    int bytes2Read = (int)Math.min(perRunBuffer, totalRunBytes
//                        - bytesReadSoFar);
//
//                    // seek to current position of this run in srcFile
//                    srcFile.seek(batchPos[minRun]);
//
//                    // load refill data into this run's pool region
//                    srcFile.read(pool, minRun * perRunBuffer, bytes2Read);
//
//                    // update loaded record count for this run
//                    runLoaded[minRun] = bytes2Read / Record.RECORD_BYTES;
//
//                    // reset consumed count since buffer was refilled
//                    runConsumed[minRun] = 0;
//
//                    // advance srcFile position past the refill data
//                    batchPos[minRun] += bytes2Read;
//                }
//                else {
//                    // no data remains; this run is completely merged
//                    runsFinished++;
//                    runDone[minRun] = true;
//                }
//            }
//        }
//
//        // flush any remaining records that did not fill the buffer
//        if (outPos > 0) {
//
//            // seek to the current write position in dstFile
//            dstFile.seek(dstPos);
//
//            // write only the filled portion of the output buffer
//            dstFile.write(pool, MEMBYTES - OUT_BYTES, outPos
//                * Record.RECORD_BYTES);
//
//            // track the bytes written in this partial flush
//            bytesWritten += outPos * Record.RECORD_BYTES;
//        }
//
//        // return total bytes written to dstFile
//        return bytesWritten;
//    }
//}









import java.nio.*;
import java.io.*;
import java.io.File;

public class ExternalSort {

    private static final int MEMBYTES = 50000;
    private static final int OUT_BYTES = 24576;
    private static final int MIN_BUF = 4096;
    private static final int MAX_RUNS_PER_PASS =
        (MEMBYTES - OUT_BYTES) / MIN_BUF;

    public static void sort(String theFileName) throws IOException {

        RandomAccessFile theFile = new RandomAccessFile(theFileName, "rw");
        RandomAccessFile tempFile = new RandomAccessFile("temp.bin", "rw");
        tempFile.setLength(0);

        byte[] pool = new byte[MEMBYTES];

        RunBuilder rb = new RunBuilder(pool, theFile.length());
        int runCount = rb.buildRuns(theFile, tempFile);
        long[] runStarts = rb.getRunStarts();
        int[] runLengths = rb.getRunLengths();

        if (runCount == 1) {
            tempFile.seek(0);
            theFile.seek(0);
            int bytesRead;
            while ((bytesRead = tempFile.read(pool)) > 0) {
                theFile.write(pool, 0, bytesRead);
            }
            theFile.close();
            tempFile.close();
            new File("temp.bin").delete();
            return;
        }

        RandomAccessFile srcFile = tempFile;
        RandomAccessFile dstFile = new RandomAccessFile("temp2.bin", "rw");
        dstFile.setLength(0);

        while (runCount > MAX_RUNS_PER_PASS) {

            int newRunCount = 0;
            long[] newRunStarts = new long[(runCount / MAX_RUNS_PER_PASS) + 2];
            int[] newRunLengths = new int[(runCount / MAX_RUNS_PER_PASS) + 2];

            long dstPos = 0;
            int runIdx = 0;

            while (runIdx < runCount) {

                int groupSize = Math.min(MAX_RUNS_PER_PASS,
                    runCount - runIdx);

                long[] gStarts = new long[groupSize];
                int[] gLengths = new int[groupSize];

                for (int i = 0; i < groupSize; i++) {
                    gStarts[i] = runStarts[runIdx + i];
                    gLengths[i] = runLengths[runIdx + i];
                }

                long bytesWritten = mergeRuns(pool, srcFile, dstFile,
                    dstPos, gStarts, gLengths, groupSize);

                newRunStarts[newRunCount] = dstPos;

                int totalRecs = 0;
                for (int i = 0; i < groupSize; i++) {
                    totalRecs += gLengths[i];
                }

                newRunLengths[newRunCount] = totalRecs;
                newRunCount++;
                dstPos += bytesWritten;
                runIdx += groupSize;
            }

            runCount = newRunCount;
            runStarts = newRunStarts;
            runLengths = newRunLengths;

            RandomAccessFile tmp = srcFile;
            srcFile = dstFile;
            dstFile = tmp;
            dstFile.setLength(0);
        }

        mergeRuns(pool, srcFile, theFile, 0, runStarts, runLengths,
            runCount);

        theFile.close();
        srcFile.close();
        dstFile.close();

        new File("temp.bin").delete();
        new File("temp2.bin").delete();
    }

    private static long mergeRuns(
        byte[] pool,
        RandomAccessFile srcFile,
        RandomAccessFile dstFile,
        long dstStart,
        long[] runStarts,
        int[] runLengths,
        int runCount)
        throws IOException {

        dstFile.seek(dstStart);
        
        int perRunBuffer = ((MEMBYTES - OUT_BYTES) / runCount
            / Record.RECORD_BYTES) * Record.RECORD_BYTES;

        ByteBuffer poolBuf = ByteBuffer.wrap(pool);
        ByteBuffer outBuf = ByteBuffer.wrap(pool, MEMBYTES - OUT_BYTES,
            OUT_BYTES);

        final int OUT_CAP = OUT_BYTES / Record.RECORD_BYTES;

        int[] runConsumed = new int[runCount];
        int[] runLoaded = new int[runCount];
        long[] batchPos = new long[runCount];
        boolean[] runDone = new boolean[runCount];

        for (int i = 0; i < runCount; i++) {
            int offset = i * perRunBuffer;
            batchPos[i] = runStarts[i];

            int bytes2Read = Math.min(perRunBuffer,
                runLengths[i] * Record.RECORD_BYTES);

            srcFile.seek(batchPos[i]);
            srcFile.read(pool, offset, bytes2Read);

            runLoaded[i] = bytes2Read / Record.RECORD_BYTES;
            batchPos[i] += bytes2Read;
        }

        // -------- MIN HEAP --------
        MergeHeap heap = new MergeHeap(runCount);

        for (int i = 0; i < runCount; i++) {
            if (runLoaded[i] > 0) {
                int offset = i * perRunBuffer;
                int key = poolBuf.getInt(offset);
                heap.insert(new MergeHeap.Node(i, key, offset));
            }
        }
        // --------------------------

        long dstPos = dstStart;
        long bytesWritten = 0;
        int outPos = 0;

        while (!heap.isEmpty()) {

            MergeHeap.Node node = heap.extractMin();
            int minRun = node.run;
            int srcOffset = node.offset;

            outBuf.put(pool, srcOffset, Record.RECORD_BYTES);
            runConsumed[minRun]++;
            outPos++;

            if (outPos == OUT_CAP) {
                dstFile.write(pool, MEMBYTES - OUT_BYTES, OUT_BYTES);
                dstPos += OUT_BYTES;
                bytesWritten += OUT_BYTES;
                outBuf.position(0);
                outPos = 0;
            }

            if (runConsumed[minRun] == runLoaded[minRun]) {

                long bytesReadSoFar = batchPos[minRun] - runStarts[minRun];
                long totalRunBytes = (long)runLengths[minRun]
                    * Record.RECORD_BYTES;

                if (bytesReadSoFar < totalRunBytes) {

                    int bytes2Read = (int)Math.min(perRunBuffer,
                        totalRunBytes - bytesReadSoFar);

                    srcFile.seek(batchPos[minRun]);
                    srcFile.read(pool,
                        minRun * perRunBuffer, bytes2Read);

                    runLoaded[minRun] =
                        bytes2Read / Record.RECORD_BYTES;
                    runConsumed[minRun] = 0;
                    batchPos[minRun] += bytes2Read;
                }
                else {
                    runDone[minRun] = true;
                    continue;
                }
            }

            int newOffset = minRun * perRunBuffer +
                runConsumed[minRun] * Record.RECORD_BYTES;

            int newKey = poolBuf.getInt(newOffset);
            heap.insert(new MergeHeap.Node(minRun, newKey, newOffset));
        }

        if (outPos > 0) {
            dstFile.write(pool, MEMBYTES - OUT_BYTES,
                outPos * Record.RECORD_BYTES);
            bytesWritten += outPos * Record.RECORD_BYTES;
        }

        return bytesWritten;
    }

    // -------- MERGE HEAP --------
    static class MergeHeap {

        static class Node {
            int run;
            int key;
            int offset;

            Node(int r, int k, int o) {
                run = r;
                key = k;
                offset = o;
            }
        }

        private Node[] heap;
        private int size;

        MergeHeap(int capacity) {
            heap = new Node[capacity];
            size = 0;
        }

        void insert(Node n) {
            heap[size] = n;
            siftUp(size);
            size++;
        }

        Node extractMin() {
            Node min = heap[0];
            heap[0] = heap[size - 1];
            size--;
            siftDown(0);
            return min;
        }

        boolean isEmpty() {
            return size == 0;
        }

        private void siftUp(int i) {
            while (i > 0) {
                int p = (i - 1) / 2;
                if (heap[i].key >= heap[p].key)
                    break;
                swap(i, p);
                i = p;
            }
        }

        private void siftDown(int i) {
            while (true) {
                int l = 2 * i + 1;
                int r = 2 * i + 2;
                int s = i;

                if (l < size && heap[l].key < heap[s].key)
                    s = l;
                if (r < size && heap[r].key < heap[s].key)
                    s = r;

                if (s == i)
                    break;

                swap(i, s);
                i = s;
            }
        }

        private void swap(int i, int j) {
            Node t = heap[i];
            heap[i] = heap[j];
            heap[j] = t;
        }
    }
}
