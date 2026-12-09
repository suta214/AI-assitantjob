package com.jobagent.matching;

public record Criterion(String key, String label, int weight, double coefficient, double points, Status status,
                        String detail) {
    public enum Status { MET, PARTIAL, MISSING, UNCERTAIN }

    static Criterion of(String key, String label, int weight, double coefficient, Status status, String detail) {
        double c = Math.max(0, Math.min(1, coefficient));
        return new Criterion(key, label, weight, Math.round(c * 100) / 100.0, Math.round(weight * c * 10) / 10.0, status, detail);
    }
}
