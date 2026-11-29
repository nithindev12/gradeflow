package com.gradeflow.server.workspace;

import com.gradeflow.exception.GradeFlowException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.Objects;

/**
 * Runs a piece of work against one teacher's {@link Workspace} inside a database
 * transaction.
 *
 * <ul>
 *   <li>{@link #read} sees a consistent snapshot and never changes anything.</li>
 *   <li>{@link #write} first locks the teacher's workspace row, so two changes by
 *       the same teacher (e.g. two browser tabs) run one after the other and roll
 *       numbers can never be handed out twice. If the work throws, everything it
 *       wrote is rolled back.</li>
 * </ul>
 */
@Service
public class WorkspaceService {

    /** A unit of work that may fail with one of GradeFlow's checked exceptions. */
    @FunctionalInterface
    public interface Work<T> {
        T run(Workspace workspace) throws GradeFlowException;
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final TransactionTemplate readTransaction;
    private final TransactionTemplate writeTransaction;

    public WorkspaceService(JdbcTemplate jdbc, Clock clock, PlatformTransactionManager transactionManager) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.readTransaction = new TransactionTemplate(transactionManager);
        this.readTransaction.setReadOnly(true);
        this.writeTransaction = new TransactionTemplate(transactionManager);
    }

    public <T> T read(String ownerId, Work<T> work) throws GradeFlowException {
        ensureWorkspace(ownerId);
        return run(readTransaction, ownerId, false, work);
    }

    public <T> T write(String ownerId, Work<T> work) throws GradeFlowException {
        ensureWorkspace(ownerId);
        return run(writeTransaction, ownerId, true, work);
    }

    private <T> T run(TransactionTemplate transaction, String ownerId, boolean lock, Work<T> work)
            throws GradeFlowException {
        try {
            return transaction.execute(status -> {
                if (lock) {
                    jdbc.queryForObject("SELECT owner_id FROM workspaces WHERE owner_id = ? FOR UPDATE",
                            String.class, ownerId);
                }
                try {
                    return work.run(new Workspace(jdbc, ownerId, clock));
                } catch (GradeFlowException e) {
                    throw new WorkFailed(e); // unchecked, so the transaction is rolled back
                }
            });
        } catch (WorkFailed e) {
            throw e.failure;
        }
    }

    /** Creates the teacher's workspace on their first request. */
    private void ensureWorkspace(String ownerId) {
        if (ownerId == null || ownerId.isBlank()) {
            throw new IllegalArgumentException("Not signed in");
        }
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM workspaces WHERE owner_id = ?",
                Integer.class, ownerId);
        if (exists != null && exists > 0) {
            return;
        }
        try {
            writeTransaction.executeWithoutResult(status ->
                    jdbc.update("INSERT INTO workspaces (owner_id, next_roll_number) VALUES (?, 1)", ownerId));
        } catch (DuplicateKeyException createdByAnotherRequest) {
            // Two first requests arrived at once; the other one created it. Nothing to do.
        }
    }

    private static final class WorkFailed extends RuntimeException {
        private final GradeFlowException failure;

        WorkFailed(GradeFlowException cause) {
            super(cause);
            this.failure = cause;
        }
    }
}
