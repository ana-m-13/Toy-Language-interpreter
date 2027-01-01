package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.exceptions.TypeCheckException;
import interpreter.model.adt.IDictionary;
import interpreter.model.adt.MyDictionary;
import interpreter.model.exp.IExp;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.type.BoolType;
import interpreter.model.type.IType;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.type.StringType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IntValue;
import interpreter.model.value.StringValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StatementTypeCheckTest {
    private final IDictionary<String, IType> typeEnv = new MyDictionary<>();

    private static IExp num() { return new ValueExp(new IntValue(7)); }
    private static IExp bool() { return new ValueExp(new BoolValue(false)); }
    private static IExp file() { return new ValueExp(new StringValue("does-not-need-to-exist.txt")); }

    @Test
    void declarationAddsItsTypeAndRejectsRedeclaration() throws MyException {
        assertSame(typeEnv, new VarDeclStmt("v", new IntType()).typecheck(typeEnv));
        assertEquals(new IntType(), typeEnv.lookup("v"));
        assertThrows(TypeCheckException.class,
                () -> new VarDeclStmt("v", new BoolType()).typecheck(typeEnv));
        assertEquals(new IntType(), typeEnv.lookup("v"));
    }

    @Test
    void compositionMakesEarlierDeclarationsAvailableToLaterStatements() throws MyException {
        IStmt program = new CompStmt(new VarDeclStmt("v", new IntType()),
                new CompStmt(new AssignStmt("v", num()), new PrintStmt(new VarExp("v"))));

        assertSame(typeEnv, program.typecheck(typeEnv));
        assertEquals(new IntType(), typeEnv.lookup("v"));
        assertThrows(TypeCheckException.class, () -> new CompStmt(
                new AssignStmt("missing", num()),
                new VarDeclStmt("missing", new IntType())).typecheck(new MyDictionary<>()));
    }

    @Test
    void assignmentRequiresADeclaredVariableWithTheSameType() throws MyException {
        typeEnv.put("v", new IntType());
        assertSame(typeEnv, new AssignStmt("v", num()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> new AssignStmt("v", bool()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> new AssignStmt("missing", num()).typecheck(typeEnv));
        assertEquals(new IntType(), typeEnv.lookup("v"));
    }

    @Test
    void assignmentComparesNestedReferenceTypes() throws MyException {
        typeEnv.put("a", new RefType(new RefType(new IntType())));
        typeEnv.put("b", new RefType(new RefType(new IntType())));
        typeEnv.put("c", new RefType(new RefType(new BoolType())));
        assertSame(typeEnv, new AssignStmt("a", new VarExp("b")).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new AssignStmt("a", new VarExp("c")).typecheck(typeEnv));
    }

    @Test
    void printChecksItsExpressionAndNopPreservesTheEnvironment() throws MyException {
        assertSame(typeEnv, new NopStmt().typecheck(typeEnv));
        for (IExp exp : new IExp[]{num(), bool(), file()})
            assertSame(typeEnv, new PrintStmt(exp).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new PrintStmt(new VarExp("missing")).typecheck(typeEnv));
        assertTrue(typeEnv.toMap().isEmpty());
    }

    @Test
    void ifAndWhileRequireBooleanConditions() throws MyException {
        assertSame(typeEnv, new IfStmt(bool(), new NopStmt(), new NopStmt()).typecheck(typeEnv));
        assertSame(typeEnv, new WhileStmt(bool(), new NopStmt()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new IfStmt(num(), new NopStmt(), new NopStmt()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> new WhileStmt(num(), new NopStmt()).typecheck(typeEnv));
    }

    @Test
    void bothIfBranchesAreCheckedAndHaveSeparateEnvironments() throws MyException {
        IStmt declaration = new VarDeclStmt("local", new IntType());
        new IfStmt(bool(), declaration, declaration).typecheck(typeEnv);
        assertFalse(typeEnv.isDefined("local"));
        assertThrows(TypeCheckException.class, () -> new IfStmt(bool(), declaration,
                new PrintStmt(new VarExp("local"))).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> new IfStmt(bool(),
                new AssignStmt("missing", num()), new NopStmt()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> new IfStmt(bool(),
                new NopStmt(), new AssignStmt("missing", num())).typecheck(typeEnv));
    }

    static Stream<Function<IStmt, IStmt>> scopes() {
        return Stream.of(body -> new IfStmt(bool(), body, new NopStmt()),
                body -> new WhileStmt(bool(), body), ForkStmt::new);
    }

    @ParameterizedTest
    @MethodSource("scopes")
    void nestedDeclarationsAreUsableInsideButUnknownAfterTheScope(Function<IStmt, IStmt> wrap)
            throws MyException {
        typeEnv.put("outer", new IntType());
        IStmt body = new CompStmt(new VarDeclStmt("local", new IntType()),
                new CompStmt(new AssignStmt("local", new VarExp("outer")),
                        new PrintStmt(new VarExp("local"))));

        assertSame(typeEnv, wrap.apply(body).typecheck(typeEnv));
        assertFalse(typeEnv.isDefined("local"));
        assertEquals(new IntType(), typeEnv.lookup("outer"));
        assertThrows(TypeCheckException.class, () -> new CompStmt(wrap.apply(body),
                new PrintStmt(new VarExp("local"))).typecheck(typeEnv));
    }

    @ParameterizedTest
    @MethodSource("scopes")
    void scopesCheckTheirBodiesEvenWithoutExecution(Function<IStmt, IStmt> wrap) {
        assertThrows(TypeCheckException.class,
                () -> wrap.apply(new AssignStmt("missing", num())).typecheck(typeEnv));
    }

    static Stream<Function<IExp, IStmt>> heapWrites() {
        return Stream.of(exp -> new NewStmt("ref", exp), exp -> new WriteHeapStmt("ref", exp));
    }

    @ParameterizedTest
    @MethodSource("heapWrites")
    void heapWritesRequireADeclaredReferenceToTheExpressionType(Function<IExp, IStmt> write)
            throws MyException {
        assertThrows(TypeCheckException.class, () -> write.apply(num()).typecheck(typeEnv));
        typeEnv.put("ref", new IntType());
        assertThrows(TypeCheckException.class, () -> write.apply(num()).typecheck(typeEnv));
        typeEnv.put("ref", new RefType(new IntType()));
        assertSame(typeEnv, write.apply(num()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> write.apply(bool()).typecheck(typeEnv));
        typeEnv.put("ref", new RefType(new RefType(new IntType())));
        typeEnv.put("inner", new RefType(new IntType()));
        assertSame(typeEnv, write.apply(new VarExp("inner")).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> write.apply(num()).typecheck(typeEnv));
    }

    static Stream<Function<IExp, IStmt>> fileOperations() {
        return Stream.of(OpenRFileStmt::new, CloseRFileStmt::new,
                exp -> new ReadFileStmt(exp, "target"));
    }

    @ParameterizedTest
    @MethodSource("fileOperations")
    void fileOperationsRequireStringExpressionsWithoutOpeningFiles(Function<IExp, IStmt> operation)
            throws MyException {
        typeEnv.put("target", new IntType());
        typeEnv.put("path", new StringType());
        assertSame(typeEnv, operation.apply(file()).typecheck(typeEnv));
        assertSame(typeEnv, operation.apply(new VarExp("path")).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> operation.apply(num()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class, () -> operation.apply(bool()).typecheck(typeEnv));
        assertThrows(TypeCheckException.class,
                () -> operation.apply(new VarExp("missing")).typecheck(typeEnv));
    }

    @Test
    void readFileRequiresADeclaredIntegerDestination() throws MyException {
        IStmt read = new ReadFileStmt(file(), "target");
        assertThrows(TypeCheckException.class, () -> read.typecheck(typeEnv));
        typeEnv.put("target", new BoolType());
        assertThrows(TypeCheckException.class, () -> read.typecheck(typeEnv));
        typeEnv.put("target", new IntType());
        assertSame(typeEnv, read.typecheck(typeEnv));
        assertEquals(new IntType(), typeEnv.lookup("target"));
    }
}
