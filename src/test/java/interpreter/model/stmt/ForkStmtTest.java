package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.exp.ReadHeapExp;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ForkStmtTest {
    @Test
    void forkCreatesAChildWithACopyOfTheSymTableAndTheSharedStructures() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new IntType()).execute(parent);
        var body = new AssignStmt("v", new ValueExp(new IntValue(32)));
        var fork = new ForkStmt(body);

        PrgState child = fork.execute(parent).orElseThrow();

        assertNotEquals(parent.getId(), child.getId());
        assertSame(parent.getHeap(), child.getHeap());
        assertSame(parent.getOut(), child.getOut());
        assertSame(parent.getFileTable(), child.getFileTable());
        assertNotSame(parent.getSymTable(), child.getSymTable());
        assertEquals(parent.getSymTable().toMap(), child.getSymTable().toMap());
        assertEquals("fork(v = 32)", fork.toString());

        assertTrue(child.oneStep().isEmpty());

        assertEquals(new IntValue(32), child.getSymTable().lookup("v"));
        assertEquals(new IntValue(0), parent.getSymTable().lookup("v"));
        assertFalse(child.isNotCompleted());
    }

    @Test
    void forkSchedulesOnlyTheBodyInTheChildAndPreservesTheParentContinuation() throws MyException {
        IStmt body = new PrintStmt(new ValueExp(new IntValue(32)));
        IStmt following = new PrintStmt(new ValueExp(new IntValue(10)));
        PrgState parent = PrgState.of(new CompStmt(new ForkStmt(body), following));
        parent.oneStep();
        var parentStack = parent.getExeStack();

        PrgState child = parent.oneStep().orElseThrow();

        assertSame(parentStack, parent.getExeStack());
        assertNotSame(parent.getExeStack(), child.getExeStack());
        assertEquals(List.of(following), parent.getExeStack().toList());
        assertEquals(List.of(body), child.getExeStack().toList());
        assertTrue(parent.getOut().toList().isEmpty());
    }

    @Test
    void laterParentVariableChangesDoNotAffectTheChild() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new IntType()).execute(parent);
        new AssignStmt("v", new ValueExp(new IntValue(10))).execute(parent);
        PrgState child = new ForkStmt(new NopStmt()).execute(parent).orElseThrow();

        new AssignStmt("v", new ValueExp(new IntValue(20))).execute(parent);
        new VarDeclStmt("parentOnly", new IntType()).execute(parent);
        new VarDeclStmt("childOnly", new IntType()).execute(child);

        assertEquals(new IntValue(10), child.getSymTable().lookup("v"));
        assertEquals(new IntValue(20), parent.getSymTable().lookup("v"));
        assertFalse(child.getSymTable().isDefined("parentOnly"));
        assertFalse(parent.getSymTable().isDefined("childOnly"));
    }

    @Test
    void childHeapWritesAndOutputAreVisibleToTheParent() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("a", new RefType(new IntType())).execute(parent);
        new NewStmt("a", new ValueExp(new IntValue(22))).execute(parent);
        IStmt body = new CompStmt(new WriteHeapStmt("a", new ValueExp(new IntValue(30))),
                new PrintStmt(new ReadHeapExp(new VarExp("a"))));
        PrgState child = new ForkStmt(body).execute(parent).orElseThrow();

        child.oneStep();
        child.oneStep();
        child.oneStep();

        assertFalse(child.isNotCompleted());
        assertEquals(new IntValue(30), parent.getHeap().get(1));
        assertEquals(List.of(new IntValue(30)), parent.getOut().toList());
        assertEquals(new RefValue(1, new IntType()), parent.getSymTable().lookup("a"));
    }

    @Test
    void childAllocationUsesTheSharedHeapButUpdatesOnlyItsOwnVariable() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("a", new RefType(new IntType())).execute(parent);
        PrgState child = new ForkStmt(new NewStmt("a", new ValueExp(new IntValue(20))))
                .execute(parent).orElseThrow();

        child.oneStep();

        assertEquals(new RefValue(1, new IntType()), child.getSymTable().lookup("a"));
        assertEquals(new RefValue(0, new IntType()), parent.getSymTable().lookup("a"));
        assertEquals(new IntValue(20), parent.getHeap().get(1));
    }

    @Test
    void forkCanCreateAnotherForkWithANewIdAndTheSameSharedStructures() throws MyException {
        IStmt body = new NopStmt();
        PrgState parent = PrgState.of(new ForkStmt(new ForkStmt(body)));

        PrgState child = parent.oneStep().orElseThrow();
        PrgState grandchild = child.oneStep().orElseThrow();

        assertNotEquals(parent.getId(), child.getId());
        assertNotEquals(parent.getId(), grandchild.getId());
        assertNotEquals(child.getId(), grandchild.getId());
        assertNotSame(child.getSymTable(), grandchild.getSymTable());
        assertNotSame(parent.getSymTable(), grandchild.getSymTable());
        assertNotSame(child.getExeStack(), grandchild.getExeStack());
        assertSame(parent.getHeap(), grandchild.getHeap());
        assertSame(parent.getOut(), grandchild.getOut());
        assertSame(parent.getFileTable(), grandchild.getFileTable());
        assertEquals(List.of(body), grandchild.getExeStack().toList());
        assertFalse(parent.isNotCompleted());
        assertFalse(child.isNotCompleted());
        assertTrue(grandchild.isNotCompleted());
    }
}
