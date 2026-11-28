package hu.rushhour;

import hu.rushhour.ui.CommandParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class CommandParserTest {
    @Test
    void splitsCommand() {
        var c = new CommandParser().parse("MOVE A 2");
        assertEquals("move", c.name());
        assertArrayEquals(new String[]{"A", "2"}, c.args());
    }

    @Test
    void parsedCommandProtectsItsArrayFromExternalChanges() {
        var original = new String[] {"A", "2"};
        var command = new CommandParser.Command("move", original);
        original[0] = "B";
        assertEquals("A", command.args()[0]);
        var exposed = command.args();
        exposed[0] = "C";
        assertEquals("A", command.args()[0]);
    }

    @Test
    void rejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> new CommandParser().parse(" "));
    }
}
