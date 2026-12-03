package interpreter.controller;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.adt.IHeap;
import interpreter.repository.IRepository;
import java.util.List;
import java.util.Set;

public class Controller {
    private final IRepository repo;
    private final boolean displayFlag;

    public Controller(IRepository repo, boolean displayFlag) {
        this.repo = repo;
        this.displayFlag = displayFlag;
    }

    public void allStep() throws MyException {
        List<PrgState> prgList = repo.getPrgList();
        for (PrgState prg : prgList) {
            repo.logPrgStateExec(prg);
            display(prg);
            while (prg.isNotCompleted()) {
                prg.oneStep();
                repo.logPrgStateExec(prg);
                collectGarbage(prgList);
                repo.logPrgStateExec(prg);
                display(prg);
            }
        }
    }

    private void collectGarbage(List<PrgState> prgList) {
        Set<Integer> roots = GarbageCollector.getAddrFromSymTable(prgList.stream()
                .flatMap(prg -> prg.getSymTable().toMap().values().stream())
                .toList());
        IHeap heap = prgList.getFirst().getHeap();
        heap.setContent(GarbageCollector.safeGarbageCollector(roots, heap.getContent()));
    }

    private void display(PrgState state) {
        if (displayFlag) {
            System.out.println(state);
        }
    }
}
