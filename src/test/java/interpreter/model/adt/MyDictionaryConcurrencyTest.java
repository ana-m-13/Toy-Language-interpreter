package interpreter.model.adt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class MyDictionaryConcurrencyTest {
    @Test
    @Timeout(15)
    void concurrentInsertionsRetainEveryEntry() throws Exception {
        IDictionary<Integer, Integer> dictionary = new MyDictionary<>();

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = IntStream.range(0, 10_000)
                    .mapToObj(i -> executor.submit(() -> dictionary.put(i, i)))
                    .toList();
            for (var result : results) {
                result.get();
            }
        }

        assertEquals(10_000, dictionary.toMap().size());
        for (int i = 0; i < 10_000; i++) {
            assertEquals(Integer.valueOf(i), dictionary.lookup(i));
        }
    }
}
