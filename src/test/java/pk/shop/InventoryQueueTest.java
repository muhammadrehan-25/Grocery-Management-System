package pk.shop;

import org.junit.jupiter.api.Test;
import pk.shop.domain.InventoryQueue;
import java.util.List;
import java.util.NoSuchElementException;
import static org.junit.jupiter.api.Assertions.*;

class InventoryQueueTest {
    @Test void dequeuesInFifoOrderAndCanBeReusedAfterEmptying() {
        InventoryQueue<String> queue = new InventoryQueue<>();
        queue.enqueue("Sugar"); queue.enqueue("Eggs"); queue.enqueue("Rice");
        assertEquals("Sugar", queue.peek()); assertEquals(3,queue.size());
        assertEquals("Sugar",queue.dequeue()); assertEquals("Eggs",queue.dequeue()); assertEquals("Rice",queue.dequeue());
        assertTrue(queue.isEmpty());
        assertThrows(NoSuchElementException.class,queue::peek);
        assertThrows(NoSuchElementException.class,queue::dequeue);
        queue.enqueue("Tea"); assertEquals("Tea",queue.peek()); assertEquals("Tea",queue.dequeue()); assertEquals(0,queue.size());
    }
    @Test void updatesPreservePositionAndSnapshotsAreIndependent() {
        InventoryQueue<String> queue=new InventoryQueue<>(); queue.enqueue("A");queue.enqueue("B");queue.enqueue("C");
        List<String> before=queue.snapshot();
        assertTrue(queue.update("B"::equals,"Updated B"));
        assertFalse(queue.update("Missing"::equals,"D"));
        assertEquals(List.of("A","Updated B","C"),queue.snapshot());
        assertEquals(List.of("A","B","C"),before);
        assertThrows(UnsupportedOperationException.class,() -> before.add("X"));
    }
    @Test void rejectsNullWithoutChangingTheQueue() {
        InventoryQueue<String> queue=new InventoryQueue<>();
        assertThrows(NullPointerException.class,() -> queue.enqueue(null)); assertTrue(queue.isEmpty());
    }
}
