package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoJob;
import com.hmd.warehouseserver.algorithm.model.Pos;

import java.util.ArrayList;
import java.util.List;

public final class Nn2Opt {

    private Nn2Opt() {
    }

    public static AlgoJob optimizeJob(AlgoJob job, Pos start, Pos drop) {
        if (job == null || job.cartons() == null || job.cartons().isEmpty()) {
            return new AlgoJob(List.of());
        }
        List<AlgoCarton> nnOrder = nearestNeighbor(job.cartons(), start, drop);
        List<AlgoCarton> optimized = twoOpt(nnOrder, start, drop);
        return new AlgoJob(optimized);
    }

    private static List<AlgoCarton> nearestNeighbor(List<AlgoCarton> cartons, Pos start, Pos drop) {
        List<AlgoCarton> remaining = new ArrayList<>(cartons);
        List<AlgoCarton> ordered = new ArrayList<>();
        Pos current = start;

        while (!remaining.isEmpty()) {
            int nearestIndex = 0;
            int minDistance = Integer.MAX_VALUE;
            for (int i = 0; i < remaining.size(); i++) {
                int distance = manhattan(current, remaining.get(i).coordinate2d());
                if (distance < minDistance) {
                    minDistance = distance;
                    nearestIndex = i;
                }
            }
            AlgoCarton next = remaining.remove(nearestIndex);
            ordered.add(next);
            current = drop;
        }

        return ordered;
    }

    private static List<AlgoCarton> twoOpt(List<AlgoCarton> cartons, Pos start, Pos drop) {
        if (cartons.size() <= 1) {
            return cartons;
        }

        List<AlgoCarton> best = new ArrayList<>(cartons);
        boolean improved = true;
        while (improved) {
            improved = false;
            for (int i = 1; i < best.size() - 1; i++) {
                for (int j = i + 1; j < best.size(); j++) {
                    List<AlgoCarton> candidate = swapRange(best, i, j);
                    int oldDistance = calculateRouteDistance(best, start, drop);
                    int newDistance = calculateRouteDistance(candidate, start, drop);
                    if (newDistance < oldDistance) {
                        best = candidate;
                        improved = true;
                    }
                }
            }
        }
        return best;
    }

    private static List<AlgoCarton> swapRange(List<AlgoCarton> source, int i, int j) {
        List<AlgoCarton> candidate = new ArrayList<>();
        candidate.addAll(source.subList(0, i));
        List<AlgoCarton> middle = new ArrayList<>(source.subList(i, j + 1));
        java.util.Collections.reverse(middle);
        candidate.addAll(middle);
        candidate.addAll(source.subList(j + 1, source.size()));
        return candidate;
    }

    private static int calculateRouteDistance(List<AlgoCarton> cartons, Pos start, Pos drop) {
        if (cartons.isEmpty()) {
            return 0;
        }
        int total = 0;
        Pos current = start;
        for (AlgoCarton carton : cartons) {
            total += manhattan(current, carton.coordinate2d());
            total += manhattan(carton.coordinate2d(), drop);
            current = drop;
        }
        return total;
    }

    private static int manhattan(Pos a, Pos b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }
}
