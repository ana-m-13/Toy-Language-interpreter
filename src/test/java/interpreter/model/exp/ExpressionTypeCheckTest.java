package interpreter.model.exp;

import interpreter.exceptions.MyException;
import interpreter.exceptions.TypeCheckException;
import interpreter.model.adt.IDictionary;
import interpreter.model.adt.MyDictionary;
import interpreter.model.type.BoolType;
import interpreter.model.type.IType;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.type.StringType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import interpreter.model.value.StringValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class ExpressionTypeCheckTest {
    private final IDictionary<String, IType> typeEnv = new MyDictionary<>();

    private static IExp num(int value) { return new ValueExp(new IntValue(value)); }
    private static IExp bool(boolean value) { return new ValueExp(new BoolValue(value)); }

    @Test
    void literalsReturnTheirTypes() throws MyException {
        assertEquals(new IntType(), num(5).typecheck(typeEnv));
        assertEquals(new BoolType(), bool(true).typecheck(typeEnv));
        assertEquals(new StringType(), new ValueExp(new StringValue("file.txt")).typecheck(typeEnv));
        assertEquals(new RefType(new IntType()),
                new ValueExp(new RefValue(0, new IntType())).typecheck(typeEnv));
    }

    @Test
    void variablesUseDeclaredTypesWithoutChangingTheEnvironment() throws MyException {
        typeEnv.put("x", new IntType());
        typeEnv.put("ref", new RefType(new BoolType()));
        var before = typeEnv.toMap();

        assertEquals(new IntType(), new VarExp("x").typecheck(typeEnv));
        assertEquals(new RefType(new BoolType()), new VarExp("ref").typecheck(typeEnv));
        assertEquals(before, typeEnv.toMap());
    }

    @Test
    void undeclaredVariableIsRejected() {
        var error = assertThrows(TypeCheckException.class,
                () -> new VarExp("missing").typecheck(typeEnv));
        assertEquals("variable missing is not declared", error.getMessage());
    }

    @ParameterizedTest
    @EnumSource(ArithOp.class)
    void arithmeticRequiresIntegersAndReturnsInteger(ArithOp op) throws MyException {
        assertEquals(new IntType(), new ArithExp(op, num(6), num(2)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ArithExp(op, bool(true), num(2)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ArithExp(op, num(6), bool(false)).typecheck(typeEnv));
    }

    @ParameterizedTest
    @EnumSource(LogicOp.class)
    void logicRequiresBooleansAndReturnsBoolean(LogicOp op) throws MyException {
        assertEquals(new BoolType(), new LogicExp(op, bool(true), bool(false)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new LogicExp(op, num(1), bool(false)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new LogicExp(op, bool(true), num(0)).typecheck(typeEnv));
    }

    @ParameterizedTest
    @EnumSource(Relop.class)
    void comparisonsRequireIntegersAndReturnBoolean(Relop op) throws MyException {
        assertEquals(new BoolType(), new RelationalExp(op, num(6), num(2)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new RelationalExp(op, bool(true), num(2)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new RelationalExp(op, num(6), bool(false)).typecheck(typeEnv));
    }

    @Test
    void heapReadReturnsTheReferencedTypeWithoutNeedingAHeap() throws MyException {
        typeEnv.put("ref", new RefType(new StringType()));
        assertEquals(new StringType(), new ReadHeapExp(new VarExp("ref")).typecheck(typeEnv));
    }

    @Test
    void nestedHeapReadsRemoveOneReferenceLevelAtATime() throws MyException {
        typeEnv.put("ref", new RefType(new RefType(new IntType())));
        IExp firstRead = new ReadHeapExp(new VarExp("ref"));
        IExp secondRead = new ReadHeapExp(firstRead);

        assertEquals(new RefType(new IntType()), firstRead.typecheck(typeEnv));
        assertEquals(new IntType(), secondRead.typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ReadHeapExp(secondRead).typecheck(typeEnv));
    }

    @Test
    void heapReadRejectsNonReferencesAndUndeclaredVariables() {
        assertThrows(TypeCheckException.class, () -> new ReadHeapExp(num(1)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> new ReadHeapExp(bool(true)).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ReadHeapExp(new ValueExp(new StringValue("text"))).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ReadHeapExp(new VarExp("missing")).typecheck(typeEnv));
    }

    @Test
    void nestedExpressionsCombineTheirResultTypes() throws MyException {
        typeEnv.put("ref", new RefType(new IntType()));
        IExp sum = new ArithExp(ArithOp.ADD, new ReadHeapExp(new VarExp("ref")), num(2));
        IExp comparison = new RelationalExp(Relop.GT, sum, num(0));
        IExp expression = new LogicExp(LogicOp.AND, comparison, bool(true));

        assertEquals(new BoolType(), expression.typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new ArithExp(ArithOp.ADD, comparison, num(1)).typecheck(typeEnv));
    }

    @Test
    void divisionByZeroHasValidTypesAndIsLeftForRuntime() throws MyException {
        assertEquals(new IntType(), new ArithExp(ArithOp.DIV, num(1), num(0)).typecheck(typeEnv));
    }

    @Test
    void logicChecksAnOperandEvenWhenItsValueWouldNotAffectTheResult() {
        assertThrows(TypeCheckException.class,
                () -> new LogicExp(LogicOp.AND, bool(false), new VarExp("missing")).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new LogicExp(LogicOp.OR, bool(true), num(1)).typecheck(typeEnv));
    }
}
