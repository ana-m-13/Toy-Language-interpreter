package interpreter.repository;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.stmt.NopStmt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RepositoryTest {
    @TempDir
    Path dir;

    @Test
    void constructorStoresOnlyTheMainProgramState() {
        PrgState main = PrgState.of(new NopStmt());
        IRepository repo = new Repository(main, dir.resolve("log.txt").toString());

        assertEquals(1, repo.getPrgList().size());
        assertSame(main, repo.getPrgList().getFirst());
    }

    @Test
    void gettingTheListReturnsAnIndependentMutableCopy() {
        PrgState main = PrgState.of(new NopStmt());
        IRepository repo = new Repository(main, dir.resolve("log.txt").toString());
        List<PrgState> retrieved = repo.getPrgList();

        assertSame(main, retrieved.getFirst());
        retrieved.clear();
        retrieved.add(PrgState.of(new NopStmt()));

        assertEquals(List.of(main), repo.getPrgList());
    }

    @Test
    void settingTheListReplacesItsContentsWithAnIndependentCopy() {
        PrgState main = PrgState.of(new NopStmt());
        PrgState child = PrgState.of(new NopStmt());
        IRepository repo = new Repository(main, dir.resolve("log.txt").toString());
        List<PrgState> previous = repo.getPrgList();
        var supplied = new ArrayList<>(List.of(child));

        repo.setPrgList(supplied);
        supplied.clear();

        assertEquals(List.of(child), repo.getPrgList());
        assertSame(child, repo.getPrgList().getFirst());
        assertEquals(List.of(main), previous);
    }

    @Test
    void repositoryCanStoreAnEmptyListAndThenBeUpdatedAgain() {
        PrgState main = PrgState.of(new NopStmt());
        IRepository repo = new Repository(main, dir.resolve("log.txt").toString());

        repo.setPrgList(List.of());
        assertTrue(repo.getPrgList().isEmpty());
        repo.setPrgList(List.of(main));
        assertEquals(List.of(main), repo.getPrgList());
    }

    @Test
    void loggingAppendsTheSpecifiedStatesWithoutChangingTheProgramList() throws Exception {
        PrgState main = PrgState.of(new NopStmt());
        PrgState child = PrgState.of(new NopStmt());
        Path log = dir.resolve("log.txt");
        IRepository repo = new Repository(main, log.toString());

        repo.logPrgStateExec(child);
        repo.logPrgStateExec(main);

        assertEquals(child.toLogString() + System.lineSeparator()
                + main.toLogString() + System.lineSeparator(), Files.readString(log));
        assertEquals(List.of(main), repo.getPrgList());
    }

    @Test
    void loggingFailureProducesAnInterpreterException() {
        PrgState main = PrgState.of(new NopStmt());
        IRepository repo = new Repository(main, dir.toString());

        var error = assertThrows(MyException.class, () -> repo.logPrgStateExec(main));

        assertTrue(error.getMessage().startsWith("cannot write the log file " + dir + ": "));
        assertEquals(List.of(main), repo.getPrgList());
    }
}
