package hu.rushhour.game;

import hu.rushhour.config.GameSettings;
import hu.rushhour.db.ScoreRepository;
import hu.rushhour.event.GameEvent;
import hu.rushhour.event.GameEventBus;
import hu.rushhour.io.BoardIo;
import hu.rushhour.io.XmlSave;
import hu.rushhour.model.Board;
import hu.rushhour.service.BoardPrinter;
import hu.rushhour.service.MoveValidator;
import hu.rushhour.ui.ConsoleMenu;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.Scanner;

/**
* Console controller: human turn, computer turn, sliding exits, save and resume.
*/
public final class Game {
  /** Number of command arguments required for a move. */
  private static final int MOVE_ARGUMENT_COUNT = 3;
  /** Stores LOG for the game. */
  private static final Logger LOG = LoggerFactory.getLogger(Game.class);
  /** Stores menu for the game. */
  private final ConsoleMenu menu = new ConsoleMenu();
  /** Stores printer for the game. */
  private final BoardPrinter printer = new BoardPrinter();
  /** Stores validator for the game. */
  private final MoveValidator validator = new MoveValidator();
  /** Stores events for the game. */
  private final GameEventBus events = new GameEventBus();
  /** Stores board for the game. */
  private Board board;
  /** Stores input for the game. */
  private final Scanner input;
  /** Stores ai for the game. */
  private final ComputerPlayer ai;
  /** Stores scores for the game. */
  private final ScoreRepository scores;
  /** Stores player for the game. */
  private String player = "Player";
  /** Stores turn for the game. */
  private Turn turn = Turn.HUMAN;

  /**
  * Creates the game controller.
  *
  * @param board initial board
  * @param input user input
  * @param random random generator
  * @param scores score repository
  */
  public Game(final Board board, final Scanner input,
      final Random random, final ScoreRepository scores) {
    this.board = board;
    this.input = input;
    this.ai = new ComputerPlayer(random);
    this.scores = scores;
  }

  /** Starts the console game. */
  public void start() {
    System.out.print("Player name: ");
    if (input.hasNextLine()) {
      String n = input.nextLine().trim();
      if (!n.isEmpty()) {
        player = n;
      }
    }
    try {
      scores.initialize();
    } catch (SQLException e) {
      System.out.println("Database error: " + e.getMessage());
    }
    LOG.info("Game started for player {}", player);
    System.out.println("Commands: " + menu.help());
    while (true) {
      System.out.println(printer.print(board));
      if (turn == Turn.COMPUTER) {
        if (computerTurn()) {
          return;
        }
        turn = Turn.HUMAN;
        continue;
      }
      System.out.print(player + "> ");
      if (!input.hasNextLine()) {
        return;
      }
      String command = input.nextLine().trim();
      if (command.isEmpty()) {
        continue;
      }
      String[] p = command.split("\\s+");
      try {
        switch (p[0].toLowerCase(Locale.ROOT)) {
          case "quit" -> {
            return;
          }
          case "help" -> System.out.println(menu.help());
          case "scores" -> {
            scores.initialize();
            System.out.println(scores.highScores());
          }
          case "save" -> {
            require(p, 2);
            BoardIo.save(board, Path.of(p[1]));
            System.out.println("Board saved.");
          }
          case "load" -> {
            require(p, 2);
            board = BoardIo.load(Path.of(p[1]));
            turn = Turn.HUMAN;
            System.out.println("Board loaded.");
          }
          case "savexml" -> {
            require(p, 2);
            XmlSave.save(Path.of(p[1]), new XmlSave.Snapshot(board, turn == Turn.HUMAN, player));
            System.out.println("Game saved.");
          }
          case "loadxml" -> {
            require(p, 2);
            XmlSave.Snapshot s = XmlSave.load(Path.of(p[1]));
            board = s.board();
            turn = s.humanTurn() ? Turn.HUMAN : Turn.COMPUTER;
            player = s.player();
            System.out.println("Game resumed.");
          }
          case "move" -> {
            require(p, MOVE_ARGUMENT_COUNT);
            char id = vehicleId(p[1]);
            int distance = Integer.parseInt(p[2]);
            if (id == GameSettings.HUMAN_CAR && board.canSlideOut(id, distance)) {
              board.slideOut(id, distance);
              events.publish(new GameEvent("move", id + " " + distance));
              finish(GameResult.HUMAN_WIN);
              return;
            }
            validator.validate(board, id, distance);
            board.move(id, distance);
            events.publish(new GameEvent("move", id + " " + distance));
            LOG.debug("Human moved {} by {}", id, distance);
            turn = Turn.COMPUTER;
          }
          default -> System.out.println("Unknown command. Type help.");
        }
      } catch (Exception e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  private boolean computerTurn() {
    Optional<Board.Move> choice = ai.choose(board);
    if (choice.isEmpty()) {
      finish(GameResult.DRAW);
      return true;
    }
    Board.Move m = choice.get();
    if (m.id() == GameSettings.COMPUTER_CAR && board.canSlideOut(m.id(), m.delta())) {
      board.slideOut(m.id(), m.delta());
      System.out.println("Computer moved " + m.id() + " by " + m.delta());
      finish(GameResult.COMPUTER_WIN);
      return true;
    }
    board.move(m.id(), m.delta());
    System.out.println("Computer moved " + m.id() + " by " + m.delta());
    LOG.debug("Computer moved {} by {}", m.id(), m.delta());
    return false;
  }

  private void finish(final GameResult result) {
    LOG.info("Game finished: {}", result);
    switch (result) {
      case HUMAN_WIN -> {
        System.out.println("You win!");
        recordWin(player);
      }
      case COMPUTER_WIN -> {
        System.out.println("Computer wins!");
        recordWin("Computer");
      }
      case DRAW -> System.out.println("No legal moves: draw.");
      default -> throw new IllegalStateException("Unknown result: " + result);
    }
  }

  private void recordWin(final String name) {
    try {
      scores.win(name);
    } catch (SQLException e) {
      System.out.println("Could not save score: " + e.getMessage());
    }
  }

  private static char vehicleId(final String text) {
    if (text.length() != 1 || !Character.isLetterOrDigit(text.charAt(0))) {
      throw new IllegalArgumentException("Vehicle id must be one character");
    }
    return Character.toUpperCase(text.charAt(0));
  }

  private static void require(final String[] p, final int n) {
    if (p.length != n) {
      throw new IllegalArgumentException("Expected " + (n - 1) + " argument(s)");
    }
  }
}
