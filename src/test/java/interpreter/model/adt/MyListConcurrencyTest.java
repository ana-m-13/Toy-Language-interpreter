package interpreter.model.adt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class MyListConcurrencyTest {
    @Test
    @Timeout(15)
    void concurrentAdditionsDoNotLoseOrDuplicateValues() throws Exception {
        IList<Integer> out = new MyList<>();

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = IntStream.range(0, 10_000)
                    .mapToObj(i -> executor.submit(() -> out.add(i)))
                    .toList();
            for (var result : results) {
                result.get();
            }
        }

        assertEquals(10_000, out.size());
        assertEquals(IntStream.range(0, 10_000).boxed().toList(),
                out.toList().stream().sorted().toList());
    }
}
