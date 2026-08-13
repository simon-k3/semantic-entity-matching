package com.vehicle.parts;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class EvaluationJobTracker {
    
    private final Map<String, EvaluationJob> jobs = new ConcurrentHashMap<>();

    public String createJob(List<PartPair> pairs) {
        String jobId = UUID.randomUUID().toString();
        EvaluationJob job = new EvaluationJob(jobId, pairs);
        jobs.put(jobId, job);
        return jobId;
    }

    public EvaluationJob getJob(String jobId) {
        return jobs.get(jobId);
    }

    public void removeJob(String jobId) {
        jobs.remove(jobId);
    }
}
