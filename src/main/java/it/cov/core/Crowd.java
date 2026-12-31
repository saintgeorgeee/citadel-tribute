package it.cov.core;

import java.util.*;

public final class Crowd {
    private Crowd() {}
    public record Spot(double x, double z) {}

    // Build the same sequence on both clients, independent of TAB and map iteration order.
    public static List<Spot> layout(Collection<Spot> ice, int count) {
        var rng = new Random(4257L);
        var cells = new TreeSet<>(Comparator.comparingDouble(Spot::x).thenComparingDouble(Spot::z));
        cells.addAll(ice);
        var left = new ArrayList<Spot>();
        var right = new ArrayList<Spot>();
        for (Spot cell : cells) {
            // Keep the entire footprint on its ice block.
            var spot = new Spot(cell.x + rng.nextDouble(-.12,.12), cell.z + rng.nextDouble(-.12,.12));
            (spot.x < 0 ? left : right).add(spot);
        }
        Collections.shuffle(left, rng);
        Collections.shuffle(right, rng);
        var seats = new ArrayList<Spot>();
        int balance = 0;
        // Reserve open space first, then fill gaps for larger audiences.
        for (double gap : new double[]{3.1, 2.1, 1.45, 1.02, .75}) {
            var a = left.iterator();
            var b = right.iterator();
            while (seats.size() < count) {
                boolean negative = balance > 0 || (balance == 0 && rng.nextBoolean());
                Spot next = take(negative ? a : b, seats, gap);
                if (next == null && gap == .75) next = take(negative ? b : a, seats, gap);
                if (next == null) break;
                seats.add(next);
                balance += next.x < 0 ? -1 : 1;
            }
            if (seats.size() == count) break;
        }
        return seats;
    }

    private static Spot take(Iterator<Spot> candidates, List<Spot> seats, double gap) {
        search: while (candidates.hasNext()) {
            var s = candidates.next();
            for (var other : seats) {
                double dx = s.x - other.x, dz = s.z - other.z;
                if (dx*dx + dz*dz < gap*gap) continue search;
            }
            candidates.remove();
            return s;
        }
        return null;
    }
}
