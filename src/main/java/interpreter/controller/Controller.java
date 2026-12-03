package interpreter.controller;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.repository.IRepository;

public class Controller {
    private final IRepository repo;
    private final boolean displayFlag;

    public Controller(IRepository repo, boolean displayFlag) {
        this.repo = repo;
        this.displayFlag = displayFlag;
    }

    public void allStep() throws MyException {
        for (PrgState prg : repo.getPrgList()) {
            repo.logPrgStateExec(prg);
            display(prg);
            while (prg.isNotCompleted()) {
                prg.oneStep();
                repo.logPrgStateExec(prg);
                prg.getHeap().setContent(GarbageCollector.safeGarbageCollector(
                        GarbageCollector.getAddrFromSymTable(prg.getSymTable().toMap().values()),
                        prg.getHeap().getContent()));
                repo.logPrgStateExec(prg);
                display(prg);
            }
        }
    }

    private void display(PrgState state) {
        if (displayFlag) {
            System.out.println(state);
        }
    }
}
