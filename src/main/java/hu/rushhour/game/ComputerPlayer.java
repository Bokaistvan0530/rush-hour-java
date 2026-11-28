package hu.rushhour.game;

import hu.rushhour.model.Board;
import hu.rushhour.model.Vehicle;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/** Veletlenszeruen kivalaszt egy mozgathato autot es egy szabalyos lepest. */
public final class ComputerPlayer {

  /** Stores random for the game. */
  private final Random random;

  /**
   * Letrehozza a szamitogepes jatekost.
   *
   * @param random veletlenszam-generator
   */
  public ComputerPlayer(final Random random) {
    this.random = Objects.requireNonNull(random);
  }

  /**
   * Kivalaszt egy veletlenszeru szabalyos lepest.
   *
   * @param board aktualis jatektabla
   * @return egy lepes, vagy ures eredmeny, ha nincs szabalyos lepes
   */
  public Optional<Board.Move> choose(final Board board) {
    List<Board.Move> moves = new ArrayList<>(board.moves());
    // B a gep sajat celjarmuve, ezert csak a B kilepo lepese valaszthato.
    board.exitMove('B').ifPresent(moves::add);
    List<Vehicle> candidates = new ArrayList<>();
    for (Vehicle v : board.vehicles()) {
      if (moves.stream().anyMatch(m -> m.id() == v.id())) {
        candidates.add(v);
      }
    }
    if (candidates.isEmpty()) {
      return Optional.empty();
    }
    char id = candidates.get(random.nextInt(candidates.size())).id();
    List<Board.Move> legal = moves.stream().filter(m -> m.id() == id).toList();
    return Optional.of(legal.get(random.nextInt(legal.size())));
  }
}
