package interpreter.model;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.exp.ValueExp;
import interpreter.model.stmt.AssignStmt;
import interpreter.support.ExecutableTestStmt;
import interpreter.model.stmt.NopStmt;
import interpreter.model.stmt.VarDeclStmt;
import interpreter.model.type.IntType;
import interpreter.model.value.IntValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class PrgStateTest {
    @Test
    void statesReceiveDistinctPositiveIds() {
        PrgState first = PrgState.of(new NopStmt());
        PrgState second = PrgState.of(new NopStmt());

        assertTrue(first.getId() > 0);
        assertTrue(second.getId() > 0);
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    @Timeout(10)
    void statesCreatedConcurrentlyReceiveDistinctIds() throws Exception {
        var tasks = new ArrayList<Callable<Integer>>();
        for (int i = 0; i < 1000; i++) {
            tasks.add(() -> PrgState.of(new NopStmt()).getId());
        }
        var ids = new HashSet<Integer>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (var result : executor.invokeAll(tasks)) {
                assertTrue(ids.add(result.get()));
            }
        }
        assertEquals(1000, ids.size());
    }

    @Test
    void completionDependsOnWhetherStatementsRemain() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        assertTrue(state.isNotCompleted());

        assertTrue(state.oneStep().isEmpty());

        assertFalse(state.isNotCompleted());
        state.getExeStack().push(new NopStmt());
        assertTrue(state.isNotCompleted());
    }

    @Test
    void oneStepReturnsNoChildAndUpdatesTheExistingState() throws MyException {
        PrgState state = PrgState.of(new AssignStmt("v", new ValueExp(new IntValue(7))));
        new VarDeclStmt("v", new IntType()).execute(state);

        assertTrue(state.oneStep().isEmpty());

        assertEquals(new IntValue(7), state.getSymTable().lookup("v"));
        assertFalse(state.isNotCompleted());
    }

    @Test
    void oneStepOnAnEmptyStackThrows() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        state.oneStep();

        var error = assertThrows(StatementException.class, state::oneStep);

        assertEquals("program state stack is empty", error.getMessage());
        assertFalse(state.isNotCompleted());
    }

    @Test
    void oneStepReturnsTheOptionalStateProducedByTheStatement() throws MyException {
        PrgState child = PrgState.of(new NopStmt());
        ExecutableTestStmt statement = parent -> {
            assertTrue(parent.getExeStack().isEmpty());
            return Optional.of(child);
        };
        PrgState parent = PrgState.of(statement);

        assertSame(child, parent.oneStep().orElseThrow());
        assertFalse(parent.isNotCompleted());
        assertTrue(child.isNotCompleted());
    }

    @Test
    void displayAndLogStartWithTheSameStableId() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        int id = state.getId();
        String prefix = "Id: " + id + "\nExeStack:";

        assertTrue(state.toString().startsWith(prefix));
        assertTrue(state.toLogString().startsWith(prefix));
        state.oneStep();
        assertEquals(id, state.getId());
        assertTrue(state.toString().startsWith(prefix));
        assertTrue(state.toLogString().startsWith(prefix));
    }
}
