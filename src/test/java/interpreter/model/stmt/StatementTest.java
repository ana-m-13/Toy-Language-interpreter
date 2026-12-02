package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.ValueExp;
import interpreter.model.type.BoolType;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StatementTest {
    private PrgState state;

    @BeforeEach
    void setUp() throws MyException {
        state = PrgState.of(new NopStmt());
        state.getExeStack().pop();
    }

    @Test
    void nopReturnsNoChildAndLeavesTheStateUnchanged() throws MyException {
        assertTrue(new NopStmt().execute(state).isEmpty());
        assertTrue(state.getExeStack().isEmpty());
        assertTrue(state.getSymTable().toMap().isEmpty());
        assertTrue(state.getOut().toList().isEmpty());
        assertTrue(state.getHeap().getContent().isEmpty());
    }

    @Test
    void compoundReturnsNoChildAndSchedulesBothStatements() throws MyException {
        IStmt first = new NopStmt();
        IStmt second = new PrintStmt(new ValueExp(new IntValue(2)));

        assertTrue(new CompStmt(first, second).execute(state).isEmpty());
        assertSame(first, state.getExeStack().pop());
        assertSame(second, state.getExeStack().pop());
        assertTrue(state.getExeStack().isEmpty());
    }

    @Test
    void printReturnsNoChildAndAppendsTheValue() throws MyException {
        assertTrue(new PrintStmt(new ValueExp(new IntValue(7))).execute(state).isEmpty());
        assertEquals(new IntValue(7), state.getOut().get(0));
        assertEquals(1, state.getOut().size());
    }

    @Test
    void referenceDeclarationsStartWithNullAddresses() throws MyException {
        new VarDeclStmt("v", new RefType(new IntType())).execute(state);
        new VarDeclStmt("a", new RefType(new RefType(new IntType()))).execute(state);

        assertEquals(new RefValue(0, new IntType()), state.getSymTable().lookup("v"));
        assertEquals(new RefValue(0, new RefType(new IntType())), state.getSymTable().lookup("a"));
    }

    @Test
    void varDeclAndRedeclarionThrows() throws MyException {
        IStmt decl = new VarDeclStmt("x", new IntType());
        assertTrue(decl.execute(state).isEmpty());
        assertEquals(new IntValue(0), state.getSymTable().lookup("x"));
        assertThrows(StatementException.class, () -> decl.execute(state));
    }

    @Test
    void assignValidUndeclaredAndTypeMismatch() throws MyException {
        new VarDeclStmt("x", new IntType()).execute(state);
        assertTrue(new AssignStmt("x", new ValueExp(new IntValue(5))).execute(state).isEmpty());
        assertEquals(new IntValue(5), state.getSymTable().lookup("x"));
        assertThrows(StatementException.class,
                () -> new AssignStmt("y", new ValueExp(new IntValue(1))).execute(state));
        assertThrows(StatementException.class,
                () -> new AssignStmt("x", new ValueExp(new BoolValue(true))).execute(state));
    }

    @Test
    void ifStmtBranchesAndNonBoolConditionThrows() throws MyException {
        IStmt thenBranch = new PrintStmt(new ValueExp(new IntValue(1)));
        IStmt elseBranch = new PrintStmt(new ValueExp(new IntValue(2)));
        assertTrue(new IfStmt(new ValueExp(new BoolValue(true)), thenBranch, elseBranch).execute(state).isEmpty());
        assertEquals(thenBranch, state.getExeStack().pop());
        assertThrows(StatementException.class,
                () -> new IfStmt(new ValueExp(new IntValue(1)), thenBranch, elseBranch).execute(state));
    }
}
