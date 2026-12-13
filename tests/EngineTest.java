import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import uz.domino.gams.Engine;

public class EngineTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        int[] wins = new int[3];
        for (int seed = 0; seed < 20000; seed++) {
            boolean drawMode = seed % 2 == 0;
            Engine g = new Engine(drawMode, true, new Random(seed));
            int steps = 0;
            while (!g.over) {
                check(++steps < 200, "round never ends, seed " + seed);
                int[] m = g.choose();
                if (m != null) check(g.play(m[0], m[1]), "legal move refused");
                else if (g.canDraw(g.turn)) check(g.draw() != null, "draw refused");
                else check(g.pass(), "pass refused");

                Set<Integer> seen = new HashSet<>();
                int count = 0;
                for (Engine.Tile t : g.stock) { seen.add(key(t)); count++; }
                for (Engine.Tile t : g.chain) { seen.add(key(t)); count++; }
                for (int p = 0; p < 2; p++)
                    for (Engine.Tile t : g.hands.get(p)) { seen.add(key(t)); count++; }
                check(seen.size() == 28 && count == 28, "tiles lost or doubled");
                for (int i = 1; i < g.chain.size(); i++)
                    check(g.chain.get(i - 1).b == g.chain.get(i).a, "broken chain");
                if (!drawMode) check(g.stock.size() == 14, "stock used in block mode");
            }
            wins[g.winner + 1]++;
            int before = g.winner;
            g.newRound();
            check(!g.over && g.chain.isEmpty() && g.hands.get(0).size() == 7, "bad new round");
            if (before >= 0) check(g.turn == before, "winner must start");
        }
        System.out.println("OK: 20000 rounds. draws=" + wins[0] + " first=" + wins[1] + " second=" + wins[2]);
    }

    static int key(Engine.Tile t) {
        return Math.min(t.a, t.b) * 10 + Math.max(t.a, t.b);
    }
}
