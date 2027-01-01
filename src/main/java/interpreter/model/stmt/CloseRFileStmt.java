package interpreter.model.stmt;
import interpreter.model.adt.IDictionary;
import interpreter.model.type.IType;
import interpreter.model.type.StringType;
import interpreter.exceptions.TypeCheckException;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import java.util.Optional;
import interpreter.model.exp.IExp;
import interpreter.model.value.StringValue;
import java.io.BufferedReader;
import java.io.IOException;

public record CloseRFileStmt(IExp exp) implements IStmt {
    @Override
    public IDictionary<String, IType> typecheck(IDictionary<String, IType> typeEnv) throws MyException {
        if (!exp.typecheck(typeEnv).equals(new StringType()))
            throw new TypeCheckException("closeRFile: " + exp + " is not a string");
        return typeEnv;
    }

    @Override
    public Optional<PrgState> execute(PrgState state) throws MyException {
        if (!(exp.eval(state.getSymTable(), state.getHeap()) instanceof StringValue(String fileName)))
            throw new StatementException("closeRFile: " + exp + " is not a string");

        var fileTable = state.getFileTable();
        if (!fileTable.isDefined(new StringValue(fileName)))
            throw new StatementException("closeRFile: file " + fileName + " is not open");

        try {
            BufferedReader reader = fileTable.lookup(new StringValue(fileName));
            reader.close();
            fileTable.remove(new StringValue(fileName));
        } catch (IOException e) {
            throw new StatementException("closeRFile: IOException closing " + fileName + ": " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override public String toString() { return "closeRFile(" + exp + ")"; }
}
