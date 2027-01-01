package interpreter.model.stmt;
import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.adt.IDictionary;
import interpreter.model.type.IType;
import java.util.Optional;

public interface IStmt {
    IDictionary<String, IType> typecheck(IDictionary<String, IType> typeEnv) throws MyException;

    Optional<PrgState> execute(PrgState state) throws MyException;
}
