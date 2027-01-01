package interpreter.controller;

import interpreter.exceptions.MyException;
import interpreter.support.ExecutableTestStmt;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.ValueExp;
import interpreter.model.stmt.CompStmt;
import interpreter.model.stmt.ForkStmt;
import interpreter.model.stmt.IStmt;
import interpreter.model.stmt.NopStmt;
import interpreter.model.stmt.PrintStmt;
import interpreter.model.value.IValue;
import interpreter.model.value.IntValue;
import interpreter.repository.Repository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class SchedulerTest {
    @TempDir
    Path dir;

    private record Round(List<Integer> ids, List<List<IStmt>> stacks, List<IValue> out) {}

    private static class RecordingRepository extends Repository {
        private final List<Round> rounds = new ArrayList<>();

        RecordingRepository(PrgState main, Path log) {
            super(main, log.toString());
        }

        @Override
        public void setPrgList(List<PrgState> states) {
            super.setPrgList(states);
            rounds.add(new Round(states.stream().map(PrgState::getId).toList(),
                    states.stream().map(state -> state.getExeStack().toList()).toList(),
                    states.isEmpty() ? List.of() : states.getFirst().getOut().toList()));
        }
    }

    @Test
    void removeCompletedPrgKeepsOnlyRunningStatesInAnIndependentMutableList() throws Exception {
        PrgState completed = PrgState.of(new NopStmt());
        completed.oneStep();
        PrgState first = PrgState.of(new NopStmt());
        PrgState second = PrgState.of(new NopStmt());
        var input = new ArrayList<>(List.of(completed, first, second));
        var controller = new Controller(new Repository(first, dir.resolve("filter.txt").toString()), false);

        List<PrgState> running = controller.removeCompletedPrg(input);

        assertEquals(List.of(first, second), running);
        running.clear();
        assertEquals(List.of(completed, first, second), input);
        assertTrue(controller.removeCompletedPrg(List.of(completed)).isEmpty());
        assertTrue(controller.removeCompletedPrg(List.of()).isEmpty());
    }

    @Test
    void childStartsInTheFollowingRoundAndEachStateTakesOneStepPerRound() throws Exception {
        IStmt childPrint = new PrintStmt(new ValueExp(new IntValue(32)));
        IStmt parentPrint = new PrintStmt(new ValueExp(new IntValue(10)));
        PrgState main = PrgState.of(new CompStmt(new ForkStmt(childPrint), parentPrint));
        Path log = dir.resolve("rounds.txt");
        var repo = new RecordingRepository(main, log);

        new Controller(repo, false).allStep();

        assertEquals(3, repo.rounds.size());
        assertEquals(1, repo.rounds.get(0).ids().size());
        Round afterFork = repo.rounds.get(1);
        assertEquals(2, afterFork.ids().size());
        assertEquals(List.of(List.of(parentPrint), List.of(childPrint)), afterFork.stacks());
        assertTrue(afterFork.out().isEmpty());
        assertEquals(List.of(10, 32), repo.rounds.get(2).out().stream()
                .map(value -> ((IntValue) value).val()).sorted().toList());
        assertEquals(List.of(List.of(), List.of()), repo.rounds.get(2).stacks());
        assertEquals(2, repo.getPrgList().size());
        assertTrue(repo.getPrgList().stream().noneMatch(PrgState::isNotCompleted));
        String text = Files.readString(log);
        for (int id : afterFork.ids()) {
            assertTrue(text.contains("Id: " + id + "\n"));
        }
    }

    @Test
    void statesInTheSameRoundExecuteInParallelAndWorkersStopAfterSuccess() throws Exception {
        var bothStarted = new CountDownLatch(2);
        Set<Thread> workers = Collections.newSetFromMap(new ConcurrentHashMap<>());
        ExecutableTestStmt barrier = state -> {
            workers.add(Thread.currentThread());
            bothStarted.countDown();
            try {
                if (!bothStarted.await(5, TimeUnit.SECONDS)) {
                    throw new StatementException("states did not execute in parallel");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new StatementException("barrier interrupted");
            }
            return Optional.empty();
        };
        PrgState main = PrgState.of(new CompStmt(new ForkStmt(barrier), barrier));

        new Controller(new Repository(main, dir.resolve("parallel.txt").toString()), false).allStep();

        assertEquals(2, workers.size());
        for (Thread worker : workers) {
            worker.join(3000);
            assertFalse(worker.isAlive());
        }
    }

    @Test
    void nestedForksContinueAfterTheirParentsComplete() throws Exception {
        PrgState main = PrgState.of(new ForkStmt(new ForkStmt(
                new PrintStmt(new ValueExp(new IntValue(7))))));
        var repo = new RecordingRepository(main, dir.resolve("nested.txt"));

        new Controller(repo, false).allStep();

        assertEquals(List.of(new IntValue(7)), main.getOut().toList());
        assertEquals(3, repo.rounds.size());
        assertEquals(3, repo.rounds.stream().flatMap(round -> round.ids().stream()).distinct().count());
        assertEquals(1, repo.getPrgList().size());
        assertNotEquals(main.getId(), repo.getPrgList().getFirst().getId());
        assertFalse(repo.getPrgList().getFirst().isNotCompleted());
    }

    @Test
    void interpreterErrorsAreUnwrappedAndWorkersStopAfterFailure() throws Exception {
        var worker = new AtomicReference<Thread>();
        var expected = new StatementException("statement failed");
        PrgState main = PrgState.of((ExecutableTestStmt) state -> {
            worker.set(Thread.currentThread());
            throw expected;
        });
        var controller = new Controller(new Repository(main, dir.resolve("failure.txt").toString()), false);

        assertSame(expected, assertThrows(StatementException.class, controller::allStep));

        worker.get().join(3000);
        assertFalse(worker.get().isAlive());
    }

    @Test
    void unexpectedWorkerErrorsBecomeInterpreterErrors() {
        PrgState main = PrgState.of((ExecutableTestStmt) state -> {
            throw new IllegalStateException("unexpected failure");
        });
        var controller = new Controller(new Repository(main, dir.resolve("unexpected.txt").toString()), false);

        var error = assertThrows(MyException.class, controller::allStep);

        assertEquals("unexpected error: java.lang.IllegalStateException: unexpected failure", error.getMessage());
    }

    @Test
    void interruptingTheSchedulerPropagatesInterruptionAndStopsWorkers() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var worker = new AtomicReference<Thread>();
        var failure = new AtomicReference<Exception>();
        PrgState main = PrgState.of((ExecutableTestStmt) state -> {
            worker.set(Thread.currentThread());
            started.countDown();
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new StatementException("worker interrupted");
            }
            return Optional.empty();
        });
        var controller = new Controller(new Repository(main, dir.resolve("interrupt.txt").toString()), false);
        Thread scheduler = new Thread(() -> {
            try {
                controller.allStep();
            } catch (Exception e) {
                failure.set(e);
            }
        });
        scheduler.start();
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            scheduler.interrupt();
            scheduler.join(3000);
            assertFalse(scheduler.isAlive());
            assertInstanceOf(InterruptedException.class, failure.get());
            worker.get().join(3000);
            assertFalse(worker.get().isAlive());
        } finally {
            release.countDown();
            scheduler.interrupt();
            scheduler.join(3000);
        }
    }

    @Test
    void noRoundsRunWhenTheRepositoryHasNoActiveStates() throws Exception {
        PrgState completed = PrgState.of(new NopStmt());
        completed.oneStep();
        Path log = dir.resolve("completed.txt");
        var repo = new RecordingRepository(completed, log);

        new Controller(repo, false).allStep();

        assertTrue(repo.rounds.isEmpty());
        assertFalse(Files.exists(log));
        repo.setPrgList(List.of());
        new Controller(repo, false).allStep();
        assertTrue(repo.getPrgList().isEmpty());
    }
}
