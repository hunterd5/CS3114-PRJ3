import java.nio.*;

/**
 * Utility class for working with fixed-size 8-byte records stored
 * in a ByteBuffer. Each record consists of two 4-byte integers:
 * a key (used for sorting) and a data value.
 *
 * @author Hunter Dillon, Katelyn Cao
 * @version Spring 2026
 */
public class Record {

    /** The size of each record in bytes (two 4-byte ints). */
    public static final int RECORD_BYTES = 8;

    /**
     * Returns the key of the record at the given byte offset in buf.
     *
     * @param buf
     *            the ByteBuffer containing the record data
     * @param byteOffset
     *            the byte position of the record within buf
     * @return the integer key value of the record
     */
    public static int getKey(ByteBuffer buf, int byteOffset) {
        // read the first 4 bytes of the record as the key
        return buf.getInt(byteOffset);
    }


    /**
     * Returns the data value of the record at the given byte offset.
     *
     * @param buf
     *            the ByteBuffer containing the record data
     * @param byteOffset
     *            the byte position of the record within buf
     * @return the integer data value of the record
     */
    public static int getData(ByteBuffer buf, int byteOffset) {
        // data field is stored 4 bytes after the key field
        return buf.getInt(byteOffset + 4);
    }


    /**
     * Swaps two records within the ByteBuffer in place.
     * recA and recB are byte offsets of the records to swap.
     *
     * @param buf
     *            the ByteBuffer containing both records
     * @param recA
     *            byte offset of the first record
     * @param recB
     *            byte offset of the second record
     */
    public static void swap(ByteBuffer buf, int recA, int recB) {
        // temporary array to hold record A while we overwrite it
        byte[] temp = new byte[RECORD_BYTES];

        for (int i = 0; i < RECORD_BYTES; i++) {
            // save byte i of record A into temp
            temp[i] = buf.get(recA + i);

            // overwrite byte i of record A with byte i of record B
            buf.put(recA + i, buf.get(recB + i));
        }

        for (int i = 0; i < RECORD_BYTES; i++) {
            // write saved byte i of record A into record B's position
            buf.put(recB + i, temp[i]);
        }
    }


    /**
     * Compares two records by their key values.
     * Returns a negative value, zero, or positive value if the key
     * of recA is less than, equal to, or greater than the key of recB.
     *
     * @param buf
     *            the ByteBuffer containing both records
     * @param recA
     *            byte offset of the first record
     * @param recB
     *            byte offset of the second record
     * @return negative, zero, or positive based on key comparison
     */
    public static int compare(ByteBuffer buf, int recA, int recB) {
        // use Integer.compare to do a safe signed integer comparison
        return Integer.compare(getKey(buf, recA), getKey(buf, recB));
    }
}
