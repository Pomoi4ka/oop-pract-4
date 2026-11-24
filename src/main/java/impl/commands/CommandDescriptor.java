package impl.commands;

import impl.commands.CommandExecutor;

public class CommandDescriptor {
    public final String description;
    public final CommandExecutor executor;

    public CommandDescriptor(String description, CommandExecutor exec) {
        this.description = description;
        this.executor = exec;
    }
}
