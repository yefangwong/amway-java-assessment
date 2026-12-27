package com.amway.assessment.calculator;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * LIFO Command History backed by ArrayDeque (preferred over legacy synchronized Stack).
 * Enforces GoF branch truncation: recording a new command clears any pending redo stack.
 */
public final class CommandHistory {

    private final Deque<CalculationCommand> undoStack = new ArrayDeque<>();
    private final Deque<CalculationCommand> redoStack = new ArrayDeque<>();

    public void record(CalculationCommand command) {
        if (command == null || !command.isReversible()) {
            return;
        }
        undoStack.push(command);
        redoStack.clear();
    }

    public Optional<CalculationCommand> undo() {
        if (undoStack.isEmpty()) {
            return Optional.empty();
        }
        CalculationCommand command = undoStack.pop();
        redoStack.push(command);
        return Optional.of(command);
    }

    public Optional<CalculationCommand> redo() {
        if (redoStack.isEmpty()) {
            return Optional.empty();
        }
        CalculationCommand command = redoStack.pop();
        undoStack.push(command);
        return Optional.of(command);
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public int undoSize() {
        return undoStack.size();
    }

    public int redoSize() {
        return redoStack.size();
    }
}
