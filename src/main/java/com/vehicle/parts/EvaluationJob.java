package com.vehicle.parts;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class EvaluationJob {
    
    public enum JobStatus {
        PENDING,
        RUNNING,
        COMPLETED,
        FAILED
    }

    private final String jobId;
    private final List<PartPair> pairs;
    private final int totalCount;
    private final AtomicInteger evaluatedCount;
    private volatile JobStatus status;
    private volatile String errorMessage;

    public EvaluationJob(String jobId, List<PartPair> pairs) {
        this.jobId = jobId;
        this.pairs = pairs;
        this.totalCount = pairs.size();
        this.evaluatedCount = new AtomicInteger(0);
        this.status = JobStatus.PENDING;
    }

    public String getJobId() {
        return jobId;
    }

    public List<PartPair> getPairs() {
        return pairs;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public int getEvaluatedCount() {
        return evaluatedCount.get();
    }

    public void incrementEvaluatedCount() {
        this.evaluatedCount.incrementAndGet();
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
