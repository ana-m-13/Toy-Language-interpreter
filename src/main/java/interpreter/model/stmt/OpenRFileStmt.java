package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import java.util.Optional;
import interpreter.model.exp.IExp;
import interpreter.model.value.StringValue;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

public record OpenRFileStmt(IExp exp) implements IStmt {
    @Override
    public Optional<PrgState> execute(PrgState state) throws MyException {
        if (!(exp.eval(state.getSymTable(), state.getHeap()) instanceof StringValue(String fileName)))
            throw new StatementException("openRFile: " + exp + " is not a string");

        var fileTable = state.getFileTable();
        if (fileTable.isDefined(new StringValue(fileName)))
            throw new StatementException("openRFile: " + fileName + " is already open");

        try {
            var reader = new BufferedReader(new FileReader(fileName));
            fileTable.put(new StringValue(fileName), reader);
        } catch (IOException e) {
            throw new StatementException("openRFile: cannot open " + fileName + ": " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override public String toString() { return "openRFile(" + exp + ")"; }
}
