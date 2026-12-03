package interpreter.repository;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class Repository implements IRepository {
    private List<PrgState> prgStates = new ArrayList<>();
    private final String logFilePath;

    public Repository(PrgState initialState, String logFilePath) {
        this.prgStates.add(initialState);
        this.logFilePath = logFilePath;
    }

    @Override
    public List<PrgState> getPrgList() {
        return new ArrayList<>(prgStates);
    }

    @Override
    public void setPrgList(List<PrgState> prgList) {
        prgStates = new ArrayList<>(prgList);
    }

    @Override
    public void logPrgStateExec(PrgState state) throws MyException {
        try (var logFile = new PrintWriter(new BufferedWriter(new FileWriter(logFilePath, true)))) {
            logFile.println(state.toLogString());
        } catch (IOException e) {
            throw new MyException("cannot write the log file " + logFilePath + ": " + e.getMessage());
        }
    }
}
