package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoJob;
import com.hmd.warehouseserver.algorithm.model.Pos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class KMeans {

    private KMeans() {
    }

    public static List<AlgoJob> cluster(List<AlgoCarton> cartons, int numberOfVehicles) {
        if (cartons == null || cartons.isEmpty() || numberOfVehicles <= 0) {
            return List.of();
        }

        int k = Math.min(numberOfVehicles, cartons.size());
        int maxPerCluster = (int) Math.ceil((double) cartons.size() / k);
        List<Pos> centroids = kMeansPlusPlusInit(cartons, k);
        List<List<AlgoCarton>> clusters = new ArrayList<>();

        for (int iter = 0; iter < 100; iter++) {
            clusters = initializeClusters(k);
            for (AlgoCarton carton : cartons) {
                assignToNearestAvailableCluster(carton, centroids, clusters, maxPerCluster);
            }
            rebalanceUnassigned(cartons, clusters);

            List<Pos> newCentroids = updateCentroids(clusters, centroids);
            boolean converged = hasConverged(centroids, newCentroids);
            centroids = newCentroids;
            if (converged) {
                break;
            }
        }

        return clusters.stream().map(AlgoJob::new).toList();
    }

    private static List<List<AlgoCarton>> initializeClusters(int k) {
        List<List<AlgoCarton>> clusters = new ArrayList<>(k);
        for (int i = 0; i < k; i++) {
            clusters.add(new ArrayList<>());
        }
        return clusters;
    }

    private static List<Pos> kMeansPlusPlusInit(List<AlgoCarton> cartons, int k) {
        List<Pos> centroids = new ArrayList<>(k);
        centroids.add(cartons.get(ThreadLocalRandom.current().nextInt(cartons.size())).coordinate2d());

        while (centroids.size() < k) {
            List<Double> distances = cartons.stream()
                    .map(c -> {
                        Pos point = c.coordinate2d();
                        double minDist = centroids.stream()
                                .mapToDouble(center -> euclideanDist(point, center))
                                .min()
                                .orElse(0.0);
                        return minDist * minDist;
                    })
                    .toList();

            double total = distances.stream().mapToDouble(Double::doubleValue).sum();
            if (total <= 0) {
                centroids.add(cartons.get(ThreadLocalRandom.current().nextInt(cartons.size())).coordinate2d());
                continue;
            }

            double random = ThreadLocalRandom.current().nextDouble(total);
            double cumulative = 0;
            for (int i = 0; i < cartons.size(); i++) {
                cumulative += distances.get(i);
                if (random <= cumulative) {
                    centroids.add(cartons.get(i).coordinate2d());
                    break;
                }
            }
        }

        return centroids;
    }

    private static void assignToNearestAvailableCluster(
            AlgoCarton carton,
            List<Pos> centroids,
            List<List<AlgoCarton>> clusters,
            int maxPerCluster
    ) {
        Pos point = carton.coordinate2d();
        List<Integer> centroidIndexes = new ArrayList<>();
        for (int i = 0; i < centroids.size(); i++) {
            centroidIndexes.add(i);
        }
        centroidIndexes.sort(Comparator.comparingDouble(i -> euclideanDist(point, centroids.get(i))));

        for (int idx : centroidIndexes) {
            if (clusters.get(idx).size() < maxPerCluster) {
                clusters.get(idx).add(carton);
                return;
            }
        }
    }

    private static void rebalanceUnassigned(List<AlgoCarton> cartons, List<List<AlgoCarton>> clusters) {
        Set<String> assigned = new HashSet<>();
        for (List<AlgoCarton> cluster : clusters) {
            for (AlgoCarton carton : cluster) {
                assigned.add(carton.id());
            }
        }

        for (AlgoCarton carton : cartons) {
            if (assigned.contains(carton.id())) {
                continue;
            }
            int smallestClusterIndex = 0;
            for (int i = 1; i < clusters.size(); i++) {
                if (clusters.get(i).size() < clusters.get(smallestClusterIndex).size()) {
                    smallestClusterIndex = i;
                }
            }
            clusters.get(smallestClusterIndex).add(carton);
        }
    }

    private static List<Pos> updateCentroids(List<List<AlgoCarton>> clusters, List<Pos> oldCentroids) {
        List<Pos> newCentroids = new ArrayList<>(clusters.size());
        for (int i = 0; i < clusters.size(); i++) {
            List<AlgoCarton> cluster = clusters.get(i);
            if (cluster.isEmpty()) {
                newCentroids.add(oldCentroids.get(i));
                continue;
            }
            double sumX = 0;
            double sumY = 0;
            for (AlgoCarton carton : cluster) {
                sumX += carton.x();
                sumY += carton.y();
            }
            int centroidX = (int) Math.round(sumX / cluster.size());
            int centroidY = (int) Math.round(sumY / cluster.size());
            newCentroids.add(new Pos(centroidX, centroidY));
        }
        return newCentroids;
    }

    private static boolean hasConverged(List<Pos> oldCentroids, List<Pos> newCentroids) {
        for (int i = 0; i < oldCentroids.size(); i++) {
            if (euclideanDist(oldCentroids.get(i), newCentroids.get(i)) >= 0.001) {
                return false;
            }
        }
        return true;
    }

    private static double euclideanDist(Pos a, Pos b) {
        long dx = (long) a.x() - b.x();
        long dy = (long) a.y() - b.y();
        return Math.sqrt(dx * dx + dy * dy);
    }
}
