package hu.rushhour.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A jatektabla szabalyait kezeli.
 * A felulet es az adatbazis nem resze.
 */
public final class Board {
  /** Maximum number of board rows. */
  private static final int MAX_ROWS = 99;

  /** Minimum number of board columns. */
  private static final int MIN_COLUMNS = 4;

  /** Maximum number of board columns. */
  private static final int MAX_COLUMNS = 26;

  /** Stores rows for the game. */
  private final int rows;
  /** Stores cols for the game. */
  private final int cols;
  /** Stores Character for the game. */
  private final Map<Character, Vehicle> vehicles = new LinkedHashMap<>();

  /**
   * Letrehoz egy jatektablat.
   *
   * @param rows a sorok szama
   * @param cols az oszlopok szama
   */
  public Board(final int rows, final int cols) {
    if (rows < 2 || rows > MAX_ROWS || cols < MIN_COLUMNS || cols > MAX_COLUMNS) {
      throw new IllegalArgumentException("Invalid board size");
    }
    this.rows = rows;
    this.cols = cols;
  }

  /**
   * Visszaadja a sorok szamat.
   *
   * @return a sorok szama
   */
  public int rows() {
    return rows;
  }

  /**
   * Visszaadja az oszlopok szamat.
   *
   * @return az oszlopok szama
   */
  public int cols() {
    return cols;
  }

  /**
   * Visszaadja a tablan levo jarmuveket.
   *
   * @return a jarmuvek listaja
   */
  public Collection<Vehicle> vehicles() {
    return List.copyOf(vehicles.values());
  }

  /**
   * Megkeresi a jarmuvet.
   *
   * @param id a jarmu azonositoja
   * @return a jarmu vagy null
   */
  public Vehicle get(final char id) {
    return vehicles.get(Character.toUpperCase(id));
  }

  /**
   * Hozzaad egy jarmuvet.
   *
   * @param v a jarmu
   */
  public void add(final Vehicle v) {
    if (v == null) {
      throw new IllegalArgumentException("Invalid placement: null");
    }
    if (vehicles.containsKey(v.id()) || !fits(v, v.id())) {
      throw new IllegalArgumentException("Invalid placement: " + v.id());
    }
    vehicles.put(v.id(), v);
  }

  private boolean fits(final Vehicle v, final char ignore) {
    for (int i = 0; i < v.length(); i++) {
      int r = v.row() + (v.horizontal() ? 0 : i);
      int c = v.col() + (v.horizontal() ? i : 0);
      if (r < 0 || r >= rows || c < 0 || c >= cols) {
        return false;
      }
      for (Vehicle other : vehicles.values()) {
        if (other.id() != ignore) {
          for (int j = 0; j < other.length(); j++) {
            int otherRow = other.row() + (other.horizontal() ? 0 : j);
            int otherCol = other.col() + (other.horizontal() ? j : 0);
            if (r == otherRow && c == otherCol) {
              return false;
            }
          }
        }
      }
    }
    return true;
  }

  /**
   * Ellenorzi, hogy egy jarmu mozgathato-e.
   *
   * @param id a jarmu azonositoja
   * @param delta az elmozdulas
   * @return igaz, ha a mozgas szabalyos
   */
  public boolean canMove(final char id, final int delta) {
    Vehicle v = get(id);
    // A long tipus megakadalyozza az Integer.MIN_VALUE tulcsordulasat.
    long distance = Math.abs((long) delta);
    if (v == null || delta == 0 || distance > Math.max(rows, cols)) {
      return false;
    }
    for (int n = 1; n <= distance; n++) {
      int step = Integer.signum(delta) * n;
      int newRow = v.row() + (v.horizontal() ? 0 : step);
      int newCol = v.col() + (v.horizontal() ? step : 0);
      if (newRow < 0 || newCol < 0) {
        return false;
      }
      Vehicle shifted = v.shifted(step);
      if (!fits(shifted, v.id())) {
        return false;
      }
    }
    return true;
  }

  /**
   * Vegrehajt egy szabalyos lepest.
   *
   * @param id jarmu azonosito
   * @param delta elmozdulas
   */
  public void move(final char id, final int delta) {
    if (!canMove(id, delta)) {
      throw new IllegalArgumentException("Illegal move");
    }
    Vehicle v = get(id);
    vehicles.put(v.id(), v.shifted(delta));
  }

  /**
   * Osszegyujti az osszes szabalyos lepest.
   *
   * @return az osszes szabalyos lepes
   */
  public List<Move> moves() {
    List<Move> result = new ArrayList<>();
    for (Vehicle v : vehicles.values()) {
      for (int d = -Math.max(rows, cols); d <= Math.max(rows, cols); d++) {
        if (canMove(v.id(), d)) {
          result.add(new Move(v.id(), d));
        }
      }
    }
    return result;
  }

  /**
   * Ellenorzi a kijarat elereset: A jobbra, B balra.
   *
   * @param id jarmu azonosito
   * @return igaz, ha a jarmu kijaratnal van
   */
  public boolean canExit(final char id) {
    char normalizedId = Character.toUpperCase(id);
    Vehicle v = get(normalizedId);
    if (v == null || !v.horizontal()) {
      return false;
    }
    return normalizedId == 'A' ? v.col() + v.length() == cols
        : normalizedId == 'B' && v.col() == 0;
  }

  /**
   * Meghatarozza a celjarmu kilepo csusztatasat. Az utolso lepes
   * egy mezovel a palya szelen tul viszi a jarmuvet. A bent megtett
   * szakasz is utkozesmentes kell legyen.
   *
   * @param id A (jobbra) vagy B (balra)
   * @return a kivezeto lepes, ha a kijarathoz vezeto ut szabad
   */
  public Optional<Move> exitMove(final char id) {
    char normalizedId = Character.toUpperCase(id);
    Vehicle v = get(normalizedId);
    if (v == null || !v.horizontal() || (normalizedId != 'A' && normalizedId != 'B')) {
      return Optional.empty();
    }
    int delta = normalizedId == 'A' ? cols - (v.col() + v.length()) + 1 : -v.col() - 1;
    int inside = delta - Integer.signum(delta);
    if (inside != 0 && !canMove(normalizedId, inside)) {
      return Optional.empty();
    }
    return Optional.of(new Move(normalizedId, delta));
  }

  /**
   * Ellenorzi, hogy pontosan a kijaraton keresztul tavozik-e a celjarmu.
   *
   * @param id celjarmu azonosito
   * @param delta az utolso csusztatas tavolsaga
   * @return igaz, ha ez szabalyos kilepes
   */
  public boolean canSlideOut(final char id, final int delta) {
    return exitMove(id).map(move -> move.delta() == delta).orElse(false);
  }

  /**
   * A celjarmuvet a megadott csusztatassal kivezeti a palyarol.
   *
   * @param id celjarmu azonosito
   * @param delta kilepo csusztatas
   */
  public void slideOut(final char id, final int delta) {
    if (!canSlideOut(id, delta)) {
      throw new IllegalArgumentException("Illegal exit slide");
    }
    vehicles.remove(Character.toUpperCase(id));
  }

  /** Ellenorzi a ket fo jarmu jelenletet. */
  public void validateHeroes() {
    Vehicle a = get('A');
    Vehicle b = get('B');
    if (a == null || b == null || !a.horizontal() || !b.horizontal()) {
      throw new IllegalArgumentException("A and B must be horizontal hero cars");
    }
  }

  /**
   * Kirajzolja a jatektablat szoveges formaban.
   *
   * @return a jatektabla szoveges kepe
   */
  public String render() {
    char[][] cells = new char[rows][cols];
    for (char[] row : cells) {
      Arrays.fill(row, '.');
    }
    for (Vehicle v : vehicles.values()) {
      for (int i = 0; i < v.length(); i++) {
        int r = v.row() + (v.horizontal() ? 0 : i);
        int c = v.col() + (v.horizontal() ? i : 0);
        cells[r][c] = v.id();
      }
    }
    StringBuilder out = new StringBuilder("   ");
    for (int c = 0; c < cols; c++) {
      out.append((char) ('a' + c)).append(' ');
    }
    out.append(System.lineSeparator());
    for (int r = 0; r < rows; r++) {
      out.append(String.format("%2d ", r + 1));
      for (char ch : cells[r]) {
        out.append(ch).append(' ');
      }
      out.append(System.lineSeparator());
    }
    return out.toString();
  }

  /**
   * Egy jarmu lepese.
   *
   * @param id jarmu azonosito
   * @param delta elmozdulas
   */
  public record Move(char id, int delta) {
  }
}
