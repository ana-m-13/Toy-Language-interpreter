package interpreter.controller;

import interpreter.model.PrgState;
import interpreter.model.type.IntType;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import interpreter.repository.Repository;
import interpreter.view.Examples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class ConcurrentExampleTest {
    @TempDir
    Path dir;

    private static class RecordingRepository extends Repository {
        private final Map<Integer, PrgState> seen = new LinkedHashMap<>();

        RecordingRepository(PrgState main, Path log) {
            super(main, log.toString());
            seen.put(main.getId(), main);
        }

        @Override
        public void setPrgList(List<PrgState> states) {
            super.setPrgList(states);
            states.forEach(state -> seen.put(state.getId(), state));
        }
    }

    @Test
    void example11UsesIndependentVariablesAndSharedHeapAndOutput() throws Exception {
        PrgState main = PrgState.of(Examples.EX11);
        var repo = new RecordingRepository(main, dir.resolve("log11.txt"));
        assertEquals(List.of(main), repo.getPrgList());

        new Controller(repo, false).allStep();

        assertEquals(2, repo.seen.size());
        PrgState child = repo.seen.values().stream()
                .filter(state -> state.getId() != main.getId()).findFirst().orElseThrow();
        assertNotSame(main.getSymTable(), child.getSymTable());
        assertNotSame(main.getExeStack(), child.getExeStack());
        assertSame(main.getHeap(), child.getHeap());
        assertSame(main.getOut(), child.getOut());
        assertSame(main.getFileTable(), child.getFileTable());
        assertEquals(new IntValue(10), main.getSymTable().lookup("v"));
        assertEquals(new IntValue(32), child.getSymTable().lookup("v"));
        assertEquals(new RefValue(1, new IntType()), main.getSymTable().lookup("a"));
        assertEquals(main.getSymTable().lookup("a"), child.getSymTable().lookup("a"));
        assertEquals(Map.of(1, new IntValue(30)), main.getHeap().getContent());
        assertEquals(List.of(10, 30, 30, 32), main.getOut().toList().stream()
                .map(value -> ((IntValue) value).val()).sorted().toList());
        assertTrue(repo.seen.values().stream().noneMatch(PrgState::isNotCompleted));
    }

    @Test
    void example11LogIdentifiesBothThreadsAndTheirOwnVariableValues() throws Exception {
        PrgState main = PrgState.of(Examples.EX11);
        Path log = dir.resolve("log11.txt");
        var repo = new RecordingRepository(main, log);

        new Controller(repo, false).allStep();

        Map<Integer, String> firstSnapshots = new LinkedHashMap<>();
        Map<Integer, String> lastSnapshots = new LinkedHashMap<>();
        for (String snapshot : Files.readString(log).split("(?m)(?=^Id: )")) {
            if (snapshot.isBlank()) continue;
            int id = Integer.parseInt(snapshot.substring(4, snapshot.indexOf('\n')).strip());
            firstSnapshots.putIfAbsent(id, snapshot);
            lastSnapshots.put(id, snapshot);
        }
        assertEquals(repo.seen.keySet(), lastSnapshots.keySet());
        assertEquals(2, lastSnapshots.size());
        int childId = lastSnapshots.keySet().stream()
                .filter(id -> id != main.getId()).findFirst().orElseThrow();
        assertTrue(firstSnapshots.get(childId).contains("v --> 10\n"));
        assertTrue(firstSnapshots.get(childId).contains("Heap:\n1 --> 22\n"));
        assertTrue(lastSnapshots.get(main.getId()).contains("v --> 10\n"));
        assertTrue(lastSnapshots.get(childId).contains("v --> 32\n"));
        for (String snapshot : lastSnapshots.values()) {
            assertTrue(snapshot.contains("ExeStack:\nSymTable:\n"));
            assertTrue(snapshot.contains("a --> (1, int)\n"));
            assertTrue(snapshot.contains("Heap:\n1 --> 30\n"));
        }
    }
}
