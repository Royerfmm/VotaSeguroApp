package com.votaseguro.desktop.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.concurrent.Task;

/**
 * Runs a network call off the JavaFX thread so the window never freezes, then delivers the result
 * or the error back on the JavaFX thread.
 */
final class BackgroundTask {

    private BackgroundTask() {
    }

    static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> onError.accept(task.getException()));
        Thread thread = new Thread(task, "votaseguro-request");
        thread.setDaemon(true);
        thread.start();
    }
}
