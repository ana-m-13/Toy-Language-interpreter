package interpreter.controller;

import interpreter.model.PrgState;
import interpreter.model.exp.ReadHeapExp;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.stmt.CompStmt;
import interpreter.model.stmt.AssignStmt;
import interpreter.model.stmt.ForkStmt;
import interpreter.model.stmt.IStmt;
import interpreter.model.stmt.NewStmt;
import interpreter.model.stmt.NopStmt;
import interpreter.model.stmt.PrintStmt;
import interpreter.model.stmt.VarDeclStmt;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import interpreter.repository.Repository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ControllerGarbageCollectorTest {
    @TempDir
    Path dir;

    @Test
    void locationReachableOnlyFromAChildSurvivesCollection() throws Exception {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new RefType(new IntType())).execute(parent);
        new NewStmt("v", new ValueExp(new IntValue(20))).execute(parent);
        PrgState child = new ForkStmt(new PrintStmt(new ReadHeapExp(new VarExp("v"))))
                .execute(parent).orElseThrow();
        new AssignStmt("v", new ValueExp(new RefValue(0, new IntType()))).execute(parent);
        var repo = new Repository(parent, dir.resolve("child-root.txt").toString());
        repo.setPrgList(List.of(parent, child));

        new Controller(repo, false).allStep();

        assertEquals(List.of(new IntValue(20)), parent.getOut().toList());
        assertEquals(Map.of(1, new IntValue(20)), parent.getHeap().getContent());
        assertEquals(new RefValue(0, new IntType()), parent.getSymTable().lookup("v"));
        assertEquals(new RefValue(1, new IntType()), child.getSymTable().lookup("v"));
        assertFalse(parent.isNotCompleted());
        assertFalse(child.isNotCompleted());
    }

    @Test
    void indirectChildReferencesSurviveWhileUnreachableLocationsAreRemoved() throws Exception {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new RefType(new IntType())).execute(parent);
        new NewStmt("v", new ValueExp(new IntValue(20))).execute(parent);
        new VarDeclStmt("a", new RefType(new RefType(new IntType()))).execute(parent);
        new NewStmt("a", new VarExp("v")).execute(parent);
        PrgState child = new ForkStmt(new PrintStmt(new ReadHeapExp(new ReadHeapExp(new VarExp("a")))))
                .execute(parent).orElseThrow();
        new AssignStmt("v", new ValueExp(new RefValue(0, new IntType()))).execute(parent);
        new AssignStmt("a", new ValueExp(new RefValue(0, new RefType(new IntType())))).execute(parent);
        new AssignStmt("v", new ValueExp(new RefValue(0, new IntType()))).execute(child);
        int garbageAddress = parent.getHeap().allocate(new IntValue(99));
        Path logPath = dir.resolve("indirect-child-root.txt");
        var repo = new Repository(parent, logPath.toString());
        repo.setPrgList(List.of(parent, child));

        new Controller(repo, false).allStep();

        assertEquals(List.of(new IntValue(20)), parent.getOut().toList());
        assertEquals(Map.of(1, new IntValue(20), 2, new RefValue(1, new IntType())),
                parent.getHeap().getContent());
        assertFalse(parent.getHeap().isDefined(garbageAddress));
        String log = Files.readString(logPath);
        assertFalse(log.contains("3 --> 99\n"));
        assertTrue(log.endsWith("Heap:\n1 --> 20\n2 --> (1, int)\n" + System.lineSeparator()));
    }

    @Test
    void controllerCollectsBeforeRoundsAndLogsBeforeAndAfterEveryStep() throws Exception {
        PrgState state = PrgState.of(new CompStmt(new NopStmt(), new NopStmt()));
        state.getHeap().allocate(new IntValue(20));
        state.getHeap().allocate(new IntValue(30));
        state.getSymTable().put("v", new RefValue(2, new IntType()));
        Path logPath = dir.resolve("collection.txt");
        var controller = new Controller(new Repository(state, logPath.toString()), false);

        controller.allStep();

        assertEquals(Map.of(2, new IntValue(30)), state.getHeap().getContent());
        String[] snapshots = Files.readString(logPath).split("ExeStack:\n");
        // Before/after each of three steps; collection happens before each round.
        assertEquals(7, snapshots.length);
        for (int i = 1; i < snapshots.length; i++) {
            assertFalse(snapshots[i].contains("1 --> 20\n"));
            assertTrue(snapshots[i].contains("2 --> 30\n"));
        }
    }

    @Test
    void completedThreadsNoLongerKeepHeapLocationsAlive() throws Exception {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new RefType(new IntType())).execute(parent);
        new NewStmt("v", new ValueExp(new IntValue(20))).execute(parent);
        PrgState child = new ForkStmt(new CompStmt(new NopStmt(),
                new PrintStmt(new ValueExp(new IntValue(0))))).execute(parent).orElseThrow();
        new AssignStmt("v", new ValueExp(new RefValue(0, new IntType()))).execute(child);
        var repo = new Repository(parent, dir.resolve("completed-roots.txt").toString());
        repo.setPrgList(List.of(parent, child));

        new Controller(repo, false).allStep();

        assertFalse(parent.isNotCompleted());
        assertFalse(child.isNotCompleted());
        assertEquals(new RefValue(1, new IntType()), parent.getSymTable().lookup("v"));
        assertTrue(parent.getHeap().getContent().isEmpty());
        assertEquals(List.of(new IntValue(0)), parent.getOut().toList());
    }

    @Test
    void ex9PrintsTwentyWithSafeCollection() throws Exception {
        IStmt program = sequence(
                new VarDeclStmt("v", new RefType(new IntType())),
                new NewStmt("v", new ValueExp(new IntValue(20))),
                new VarDeclStmt("a", new RefType(new RefType(new IntType()))),
                new NewStmt("a", new VarExp("v")),
                new NewStmt("v", new ValueExp(new IntValue(30))),
                new PrintStmt(new ReadHeapExp(new ReadHeapExp(new VarExp("a")))));
        PrgState state = PrgState.of(program);
        Path logPath = dir.resolve("safe-ex9.txt");
        var controller = new Controller(new Repository(state, logPath.toString()), false);

        controller.allStep();

        assertEquals(List.of(new IntValue(20)), state.getOut().toList());
        assertTrue(state.getExeStack().isEmpty());
        assertEquals(Map.of(1, new IntValue(20), 2, new RefValue(1, new IntType()), 3, new IntValue(30)),
                state.getHeap().getContent());
        String log = Files.readString(logPath);
        assertTrue(log.contains("Heap:\n1 --> 20\n2 --> (1, int)\n3 --> 30\n"));
        assertFalse(log.contains("Heap:\n2 --> (1, int)\n3 --> 30\n"));
    }

    @Test
    void reallocationCollectsTheOldLocationAndLogsItsRemoval() throws Exception {
        PrgState state = PrgState.of(sequence(
                new VarDeclStmt("v", new RefType(new IntType())),
                new NewStmt("v", new ValueExp(new IntValue(20))),
                new NewStmt("v", new ValueExp(new IntValue(30))),
                new PrintStmt(new ReadHeapExp(new VarExp("v")))));
        Path logPath = dir.resolve("reallocation.txt");

        new Controller(new Repository(state, logPath.toString()), false).allStep();

        assertEquals(List.of(new IntValue(30)), state.getOut().toList());
        assertEquals(Map.of(2, new IntValue(30)), state.getHeap().getContent());
        String log = Files.readString(logPath);
        assertTrue(log.contains("Heap:\n1 --> 20\n2 --> 30\n"));
        assertTrue(log.contains("Heap:\n2 --> 30\n"));
    }

    private static IStmt sequence(IStmt... statements) {
        IStmt result = statements[statements.length - 1];
        for (int i = statements.length - 2; i >= 0; i--) {
            result = new CompStmt(statements[i], result);
        }
        return result;
    }
}
