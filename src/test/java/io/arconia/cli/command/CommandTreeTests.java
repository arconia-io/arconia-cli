package io.arconia.cli.command;

import java.util.ArrayList;
import java.util.List;

import org.aesh.command.Command;
import org.aesh.command.CommandDefinition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the conventions that every command of the CLI must follow.
 */
class CommandTreeTests {

    @Test
    void everyCommandExtendsBaseCommand() {
        // Aesh only propagates the global options when every command on the path declares them,
        // which the base class guarantees. Otherwise, they would be accepted but silently ignored.
        assertThat(allCommands()).allSatisfy(command -> assertThat(BaseCommand.class).isAssignableFrom(command));
    }

    @Test
    void everyGroupCommandExtendsBaseGroupCommand() {
        assertThat(allCommands())
                .filteredOn(command -> definition(command).groupCommands().length > 0)
                .allSatisfy(command -> assertThat(BaseGroupCommand.class).isAssignableFrom(command));
    }

    @Test
    void everyCommandGeneratesHelp() {
        assertThat(allCommands()).allSatisfy(command -> assertThat(definition(command).generateHelp())
                .as("generateHelp for %s", command.getSimpleName())
                .isTrue());
    }

    @Test
    void everyCommandHasDescription() {
        assertThat(allCommands()).allSatisfy(command -> assertThat(definition(command).description())
                .as("description for %s", command.getSimpleName())
                .isNotBlank());
    }

    private static List<Class<?>> allCommands() {
        List<Class<?>> commands = new ArrayList<>();
        collect(ArconiaCommand.class, commands);
        return commands;
    }

    private static void collect(Class<?> command, List<Class<?>> commands) {
        commands.add(command);
        for (Class<? extends Command> child : definition(command).groupCommands()) {
            collect(child, commands);
        }
    }

    private static CommandDefinition definition(Class<?> command) {
        CommandDefinition definition = command.getAnnotation(CommandDefinition.class);
        assertThat(definition).as("@CommandDefinition on %s", command.getSimpleName()).isNotNull();
        return definition;
    }

}
