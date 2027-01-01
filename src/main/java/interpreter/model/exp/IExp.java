package interpreter.model.exp;

import interpreter.exceptions.MyException;
import interpreter.model.adt.IDictionary;
import interpreter.model.adt.IHeap;
import interpreter.model.type.IType;
import interpreter.model.value.IValue;

public interface IExp {
    IType typecheck(IDictionary<String, IType> typeEnv) throws MyException;

    IValue eval(IDictionary<String, IValue> symTable, IHeap heap) throws MyException;
}
