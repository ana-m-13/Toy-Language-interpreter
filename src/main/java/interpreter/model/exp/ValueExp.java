package interpreter.model.exp;

import interpreter.exceptions.MyException;
import interpreter.model.adt.IDictionary;
import interpreter.model.adt.IHeap;
import interpreter.model.type.IType;
import interpreter.model.value.IValue;

public record ValueExp(IValue value) implements IExp {
    @Override
    public IType typecheck(IDictionary<String, IType> typeEnv) {
        return value.getType();
    }

    @Override
    public IValue eval(IDictionary<String, IValue> symTable, IHeap heap) throws MyException {
        return value;
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
