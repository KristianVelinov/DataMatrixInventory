package com.inventory.desktop.ui;

import com.inventory.client.ApiException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.stage.Window;

/**
 * Runs requests off the user interface thread and brings the outcome back to it. Every request
 * goes through here, so errors and expired sessions are handled in one place.
 *
 * <p>All methods must be called on the user interface thread.
 */
public final class Tasks implements AutoCloseable {

    /** What the application does about failures that concern every screen. */
    public interface Failures {

        /** The token of the current session, or {@code null}. */
        String token();

        /** The session is no longer accepted. */
        void signedOut(ApiException error);

        /** The user lost a right they seemed to have: what is shown may be out of date. */
        void forbidden();
    }

    /** A request without a result. */
    @FunctionalInterface
    public interface Action {
        void run() throws Exception;
    }

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper(false);
    private final Supplier<Window> window;
    private final Failures failures;
    private int running;

    public Tasks(Supplier<Window> window, Failures failures) {
        this.window = window;
        this.failures = failures;
    }

    /** Whether any request is under way. */
    public ReadOnlyBooleanProperty busyProperty() {
        return busy.getReadOnlyProperty();
    }

    public <T> void run(Callable<T> work, Consumer<T> done) {
        run(work, done, error -> false);
    }

    public void act(Action work, Runnable done) {
        run(() -> {
            work.run();
            return null;
        }, nothing -> done.run());
    }

    /**
     * @param handled looks at a failure first; returning {@code false} shows the usual message
     */
    public <T> void run(Callable<T> work, Consumer<T> done, Predicate<Throwable> handled) {
        String token = failures.token();
        running++;
        busy.set(true);
        executor.execute(() -> {
            T result = null;
            Throwable error = null;
            try {
                result = work.call();
            } catch (Throwable e) {
                error = e;
            }
            T value = result;
            Throwable failure = error;
            Platform.runLater(() -> {
                busy.set(--running > 0);
                if (failure == null) {
                    done.accept(value);
                } else {
                    report(failure, token, handled);
                }
            });
        });
    }

    private void report(Throwable error, String tokenUsed, Predicate<Throwable> handled) {
        if (error instanceof ApiException api && api.isSignedOut() && tokenUsed != null) {
            // Late answers of an earlier session must not end the current one.
            if (tokenUsed.equals(failures.token())) {
                failures.signedOut(api);
            }
            return;
        }
        if (error instanceof ApiException api && api.isForbidden()) {
            failures.forbidden();
        }
        if (handled.test(error)) {
            return;
        }
        if (!(error instanceof ApiException)) {
            System.getLogger(Tasks.class.getName()).log(System.Logger.Level.WARNING, "Request failed", error);
        }
        Dialogs.error(window.get(), Format.message(error));
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
