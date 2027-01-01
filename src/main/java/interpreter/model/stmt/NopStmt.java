package interpreter.model.stmt;
import interpreter.model.adt.IDictionary;
import interpreter.model.type.IType;
import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import java.util.Optional;

public record NopStmt() implements IStmt {
    @Override
    public IDictionary<String, IType> typecheck(IDictionary<String, IType> typeEnv) throws MyException {
        return typeEnv;
    }

    @Override
    public Optional<PrgState> execute(PrgState state) { return Optional.empty(); }
    @Override
    public String toString() { return "nop"; }
}
