package interpreter.support;

import interpreter.model.adt.IDictionary;
import interpreter.model.stmt.IStmt;
import interpreter.model.type.IType;

/** Runtime-only test statements used to control scheduler behaviour. */
@FunctionalInterface
public interface ExecutableTestStmt extends IStmt {
    @Override
    default IDictionary<String, IType> typecheck(IDictionary<String, IType> typeEnv) {
        throw new UnsupportedOperationException("runtime-only test statement");
    }
}
