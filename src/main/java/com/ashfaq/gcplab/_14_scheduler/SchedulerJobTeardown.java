package com.ashfaq.gcplab._14_scheduler;

import com.google.cloud.scheduler.v1.CloudSchedulerClient;
import com.google.cloud.scheduler.v1.CloudSchedulerSettings;

/**
 * Cleanup. Deletes the order-reminder job. Run it when you finish, because
 * a job left behind keeps firing every minute and keeps publishing.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._14_scheduler.SchedulerJobTeardown
 */
public final class SchedulerJobTeardown {

    private SchedulerJobTeardown() {
    }

    public static void main(String[] args) throws Exception {
        try (CloudSchedulerClient scheduler = CloudSchedulerClient.create(
                CloudSchedulerSettings.newBuilder()
                        .setCredentialsProvider(SchedulerConfig.newCredentials())
                        .build())) {
            scheduler.deleteJob(SchedulerConfig.ORDER_REMINDER_JOB);
            System.out.println("Job deleted: " + SchedulerConfig.ORDER_REMINDER_JOB);
        }
    }
}
