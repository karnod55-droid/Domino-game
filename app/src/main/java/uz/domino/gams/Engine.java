package uz.domino.gams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Domino rules for one human (0) against the computer (1). No Android code here. */
public class Engine {
    public static final int LEFT = 0, RIGHT = 1;

    public static final class Tile {
        public final int a, b;
        public Tile(int a, int b) { this.a = a; this.b = b; }
        public boolean has(int n) { return a == n || b == n; }
        public int pips() { return a + b; }
        public boolean isDouble() { return a == b; }
    }

    public final List<Tile> stock = new ArrayList<>();
    public final List<List<Tile>> hands = new ArrayList<>();
    /** Tiles on the table, left to right, each turned so that a is its left side. */
    public final List<Tile> chain = new ArrayList<>();
    public final boolean drawMode;
    public final boolean smart;
    public final int[] score = new int[2];
    public int turn;
    public boolean over;
    /** Winner of the finished round: 0, 1, or -1 for a draw. */
    public int winner = -1;
    public int points;
    private int passes;
    private final Random random;

    public Engine(boolean drawMode, boolean smart, Random random) {
        this.drawMode = drawMode;
        this.smart = smart;
        this.random = random;
        hands.add(new ArrayList<Tile>());
        hands.add(new ArrayList<Tile>());
        newRound();
    }

    public void newRound() {
        int previous = over ? winner : -1;
        stock.clear();
        chain.clear();
        hands.get(0).clear();
        hands.get(1).clear();
        for (int a = 0; a <= 6; a++)
            for (int b = a; b <= 6; b++) stock.add(new Tile(a, b));
        Collections.shuffle(stock, random);
        for (int i = 0; i < 7; i++)
            for (List<Tile> hand : hands) hand.add(stock.remove(stock.size() - 1));
        turn = previous >= 0 ? previous : (strength(0) >= strength(1) ? 0 : 1);
        over = false;
        winner = -1;
        points = 0;
        passes = 0;
    }

    /** The highest double starts; without doubles, the heaviest tile. */
    private int strength(int player) {
        int best = 0;
        for (Tile t : hands.get(player)) best = Math.max(best, t.isDouble() ? 100 + t.a : t.pips());
        return best;
    }

    public int end(int side) {
        if (chain.isEmpty()) return -1;
        return side == LEFT ? chain.get(0).a : chain.get(chain.size() - 1).b;
    }

    public boolean fits(Tile t, int side) { return chain.isEmpty() || t.has(end(side)); }

    public boolean playable(Tile t) { return fits(t, LEFT) || fits(t, RIGHT); }

    public boolean canPlay(int player) {
        for (Tile t : hands.get(player)) if (playable(t)) return true;
        return false;
    }

    public boolean canDraw(int player) { return drawMode && !stock.isEmpty() && !canPlay(player); }

    public boolean play(int index, int side) {
        if (over || index < 0 || index >= hands.get(turn).size()) return false;
        Tile t = hands.get(turn).get(index);
        if (!fits(t, side)) return false;
        hands.get(turn).remove(index);
        if (chain.isEmpty()) {
            chain.add(t);
        } else if (side == LEFT) {
            chain.add(0, t.b == end(LEFT) ? t : new Tile(t.b, t.a));
        } else {
            chain.add(t.a == end(RIGHT) ? t : new Tile(t.b, t.a));
        }
        passes = 0;
        if (hands.get(turn).isEmpty()) finish(turn, pips(1 - turn));
        else turn = 1 - turn;
        return true;
    }

    public Tile draw() {
        if (over || !canDraw(turn)) return null;
        Tile t = stock.remove(stock.size() - 1);
        hands.get(turn).add(t);
        return t;
    }

    public boolean pass() {
        if (over || canPlay(turn) || canDraw(turn)) return false;
        passes++;
        if (passes >= 2) {
            int mine = pips(0), theirs = pips(1);
            if (mine == theirs) finish(-1, 0);
            else finish(mine < theirs ? 0 : 1, Math.abs(mine - theirs));
        } else {
            turn = 1 - turn;
        }
        return true;
    }

    public int pips(int player) {
        int sum = 0;
        for (Tile t : hands.get(player)) sum += t.pips();
        return sum;
    }

    private void finish(int who, int gained) {
        over = true;
        winner = who;
        points = gained;
        if (who >= 0) score[who] += gained;
    }

    /** Chooses a move for the player in turn as {index, side}, or null. */
    public int[] choose() {
        List<Tile> hand = hands.get(turn);
        List<int[]> moves = new ArrayList<>();
        for (int i = 0; i < hand.size(); i++)
            for (int side = LEFT; side <= RIGHT; side++)
                if (fits(hand.get(i), side)) moves.add(new int[]{i, side});
        if (moves.isEmpty()) return null;
        if (!smart) return moves.get(random.nextInt(moves.size()));
        int[] best = null;
        int bestValue = Integer.MIN_VALUE;
        for (int[] m : moves) {
            Tile t = hand.get(m[0]);
            int open = chain.isEmpty() ? t.b : (t.a == end(m[1]) ? t.b : t.a);
            int value = t.pips() + (t.isDouble() ? 8 : 0);
            for (Tile other : hand) if (other != t && other.has(open)) value += 4;
            if (value > bestValue) { bestValue = value; best = m; }
        }
        return best;
    }
}
