package interpreter.model.adt;

import interpreter.model.value.IntValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.HashSet;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class MyHeapConcurrencyTest {
    @Test
    @Timeout(15)
    void concurrentAllocationsGetDistinctAddresses() throws Exception {
        IHeap heap = new MyHeap();
        var addresses = new HashSet<Integer>();

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = IntStream.range(0, 10_000)
                    .mapToObj(i -> executor.submit(() -> heap.allocate(new IntValue(i))))
                    .toList();
            for (int i = 0; i < results.size(); i++) {
                int address = results.get(i).get();
                assertTrue(address > 0);
                assertTrue(addresses.add(address), "duplicate allocation address");
                assertEquals(new IntValue(i), heap.get(address));
            }
        }

        assertEquals(10_000, addresses.size());
        assertEquals(10_000, heap.getContent().size());
        assertEquals(10_001, heap.allocate(new IntValue(-1)));
    }
}
