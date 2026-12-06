package pk.shop.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** Linked-node FIFO queue. Traversal and updates never reorder inventory. */
public final class InventoryQueue<T> {
    private static final class Node<T> {
        T value;
        Node<T> next;
        Node(T value) { this.value = value; }
    }
    private Node<T> front;
    private Node<T> rear;
    private int size;

    public void enqueue(T value) {
        Node<T> node = new Node<>(Objects.requireNonNull(value));
        if (rear == null) front = node; else rear.next = node;
        rear = node;
        size++;
    }

    public T dequeue() {
        T value = peek();
        front = front.next;
        if (front == null) rear = null;
        size--;
        return value;
    }

    public T peek() {
        if (front == null) throw new NoSuchElementException("Inventory queue is empty.");
        return front.value;
    }

    public Optional<T> find(Predicate<T> predicate) {
        for (Node<T> node = front; node != null; node = node.next)
            if (predicate.test(node.value)) return Optional.of(node.value);
        return Optional.empty();
    }

    public boolean update(Predicate<T> predicate, T replacement) {
        Objects.requireNonNull(replacement);
        for (Node<T> node = front; node != null; node = node.next) {
            if (predicate.test(node.value)) { node.value = replacement; return true; }
        }
        return false;
    }

    public List<T> snapshot() {
        List<T> values = new ArrayList<>(size);
        for (Node<T> node = front; node != null; node = node.next) values.add(node.value);
        return List.copyOf(values);
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
}
