package interpreter.model.stmt;
import interpreter.model.adt.IDictionary;
import interpreter.model.type.IType;
import interpreter.model.type.RefType;
import interpreter.exceptions.TypeCheckException;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import java.util.Optional;
import interpreter.model.exp.IExp;
import interpreter.model.value.IValue;
import interpreter.model.value.RefValue;

public record NewStmt(String varName, IExp exp) implements IStmt {
    @Override
    public IDictionary<String, IType> typecheck(IDictionary<String, IType> typeEnv) throws MyException {
        if (!typeEnv.isDefined(varName))
            throw new TypeCheckException("new: variable " + varName + " is not declared");
        IType typeVar = typeEnv.lookup(varName);
        IType typeExp = exp.typecheck(typeEnv);
        if (!typeVar.equals(new RefType(typeExp)))
            throw new TypeCheckException("new: the variable has type " + typeVar
                    + ", the expression has type " + typeExp);
        return typeEnv;
    }

    @Override
    public Optional<PrgState> execute(PrgState state) throws MyException {
        var symTable = state.getSymTable();
        if (!symTable.isDefined(varName))
            throw new StatementException("new: " + varName + " is not declared");
        if (!(symTable.lookup(varName) instanceof RefValue ref))
            throw new StatementException("new: " + varName + " is not a reference");

        IValue value = exp.eval(symTable, state.getHeap());
        if (!value.getType().equals(ref.locationType()))
            throw new StatementException("new: " + exp + " has type " + value.getType()
                    + ", expected " + ref.locationType());

        int address = state.getHeap().allocate(value);
        symTable.update(varName, new RefValue(address, ref.locationType()));
        return Optional.empty();
    }

    @Override
    public String toString() { return "new(" + varName + ", " + exp + ")"; }
}
