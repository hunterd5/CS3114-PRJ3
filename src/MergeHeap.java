class MergeHeap {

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

    public MergeHeap(int capacity) {
        heap = new Node[capacity];
        size = 0;
    }

    public void insert(Node n) {
        heap[size] = n;
        siftUp(size);
        size++;
    }

    public Node extractMin() {
        Node min = heap[0];
        heap[0] = heap[size - 1];
        size--;
        siftDown(0);
        return min;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    private void siftUp(int i) {
        while (i > 0) {
            int parent = (i - 1) / 2;
            if (heap[i].key >= heap[parent].key)
                break;

            swap(i, parent);
            i = parent;
        }
    }

    private void siftDown(int i) {
        while (true) {
            int left = 2 * i + 1;
            int right = 2 * i + 2;
            int smallest = i;

            if (left < size && heap[left].key < heap[smallest].key)
                smallest = left;

            if (right < size && heap[right].key < heap[smallest].key)
                smallest = right;

            if (smallest == i)
                break;

            swap(i, smallest);
            i = smallest;
        }
    }

    private void swap(int i, int j) {
        Node temp = heap[i];
        heap[i] = heap[j];
        heap[j] = temp;
    }
}
