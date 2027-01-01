package interpreter;

import interpreter.exceptions.MyException;
import interpreter.exceptions.TypeCheckException;
import interpreter.model.adt.MyDictionary;
import interpreter.model.exp.ArithExp;
import interpreter.model.exp.ArithOp;
import interpreter.model.exp.RelationalExp;
import interpreter.model.exp.Relop;
import interpreter.model.exp.ReadHeapExp;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.stmt.*;
import interpreter.model.type.BoolType;
import interpreter.model.type.IntType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IntValue;
import interpreter.view.Examples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TypeCheckerTest {
    static Stream<Arguments> validExamples() {
        return Stream.of(
                Arguments.of("Ex1", Examples.EX1),
                Arguments.of("Ex2", Examples.EX2),
                Arguments.of("Ex3", Examples.EX3),
                Arguments.of("Ex4", Examples.EX4),
                Arguments.of("Ex5", Examples.EX5),
                Arguments.of("Ex6", Examples.EX6),
                Arguments.of("Ex7", Examples.EX7),
                Arguments.of("Ex8", Examples.EX8),
                Arguments.of("Ex9", Examples.EX9),
                Arguments.of("Ex10", Examples.EX10),
                Arguments.of("Ex11", Examples.EX11));
    }

    @ParameterizedTest(name = "{0} is well typed")
    @MethodSource("validExamples")
    void previousExamplesAreAccepted(String name, IStmt program) throws MyException {
        program.typecheck(new MyDictionary<>());
    }

    static Stream<Arguments> invalidPrograms() {
        return Stream.of(
                Arguments.of("assignment of bool to int", Examples.EX12,
                        "the variable has type int, the expression has type bool"),
                Arguments.of("allocation of bool into Ref(int)", Examples.EX13,
                        "the variable has type Ref(int), the expression has type bool"),
                Arguments.of("integer while condition",
                        new CompStmt(new VarDeclStmt("v", new IntType()),
                                new WhileStmt(new VarExp("v"), new PrintStmt(new VarExp("v")))),
                        "is not a boolean"),
                Arguments.of("heap read of an integer",
                        new CompStmt(new VarDeclStmt("v", new IntType()),
                                new PrintStmt(new ReadHeapExp(new VarExp("v")))),
                        "is not a reference"),
                Arguments.of("branch variable used after if",
                        new CompStmt(new VarDeclStmt("c", new BoolType()),
                                new CompStmt(new AssignStmt("c", new ValueExp(new BoolValue(true))),
                                        new CompStmt(new IfStmt(new VarExp("c"),
                                                new VarDeclStmt("x", new IntType()),
                                                new VarDeclStmt("x", new IntType())),
                                                new PrintStmt(new VarExp("x"))))),
                        "variable x is not declared"),
                Arguments.of("child variable used by parent",
                        new CompStmt(new VarDeclStmt("v", new IntType()),
                                new CompStmt(new ForkStmt(new VarDeclStmt("w", new IntType())),
                                        new PrintStmt(new VarExp("w")))),
                        "variable w is not declared"),
                Arguments.of("type error in an untaken branch",
                        new CompStmt(new VarDeclStmt("v", new IntType()),
                                new IfStmt(new RelationalExp(Relop.LT, new VarExp("v"),
                                        new ValueExp(new IntValue(1))),
                                        new PrintStmt(new VarExp("v")),
                                        new PrintStmt(new ArithExp(ArithOp.ADD,
                                                new ValueExp(new BoolValue(true)),
                                                new ValueExp(new IntValue(1)))))),
                        "is not an integer"));
    }

    @ParameterizedTest(name = "Reject {0}")
    @MethodSource("invalidPrograms")
    void illTypedProgramsAreRejectedWithTheExpectedReason(String name, IStmt program, String reason) {
        var error = assertThrows(TypeCheckException.class,
                () -> program.typecheck(new MyDictionary<>()));
        assertTrue(error.getMessage().contains(reason), error::getMessage);
    }

    @Test
    void exampleCatalogKeepsExistingNumbersAndIncludesTheInvalidDemonstrations() {
        assertEquals(List.of(Examples.EX1, Examples.EX2, Examples.EX3, Examples.EX4, Examples.EX5,
                Examples.EX6, Examples.EX7, Examples.EX8, Examples.EX9, Examples.EX10, Examples.EX11,
                Examples.EX12, Examples.EX13), Examples.all());
    }
}
