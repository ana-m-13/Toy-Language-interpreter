package interpreter.model.exp;

import interpreter.exceptions.ADTException;
import interpreter.exceptions.ExpressionException;
import interpreter.exceptions.MyException;
import interpreter.exceptions.TypeCheckException;
import interpreter.model.adt.IDictionary;
import interpreter.model.adt.IHeap;
import interpreter.model.type.IType;
import interpreter.model.value.IValue;

public record VarExp(String id) implements IExp {
    @Override
    public IType typecheck(IDictionary<String, IType> typeEnv) throws MyException {
        if (!typeEnv.isDefined(id))
            throw new TypeCheckException("variable " + id + " is not declared");
        return typeEnv.lookup(id);
    }

    @Override
    public IValue eval(IDictionary<String, IValue> symTable, IHeap heap) throws MyException {
        try {
            return symTable.lookup(id);
        } catch (ADTException e) {
            throw new ExpressionException("variable " + id + " is not defined");
        }
    }

    @Override
    public String toString() {
        return id;
    }
}
