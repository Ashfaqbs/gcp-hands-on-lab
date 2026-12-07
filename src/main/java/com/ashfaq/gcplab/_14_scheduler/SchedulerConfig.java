package com.ashfaq.gcplab._14_scheduler;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ImpersonatedCredentials;
import com.google.cloud.scheduler.v1.JobName;
import com.google.cloud.scheduler.v1.LocationName;

import java.util.List;

/**
 * Names and credentials shared by the scheduler demo classes.
 *
 * Update PROJECT_ID when you move to a new project. LOCATION is the region
 * the Scheduler job lives in - it does not have to match where Pub/Sub or
 * any other resource lives, but pick one region and stay with it.
 */
final class SchedulerConfig {

    static final String PROJECT_ID = "project-3d2fd1eb-6dd8-40b6-958";
    static final String SERVICE_ACCOUNT_EMAIL =
            "backend-dev-sa@" + PROJECT_ID + ".iam.gserviceaccount.com";

    static final String LOCATION = "us-central1";
    static final LocationName PARENT = LocationName.of(PROJECT_ID, LOCATION);
    static final JobName ORDER_REMINDER_JOB = JobName.of(PROJECT_ID, LOCATION, "order-reminder-job");

    /** Every minute, so a demo run does not need to wait long to see it fire. */
    static final String SCHEDULE = "* * * * *";
    static final String TIME_ZONE = "Etc/UTC";

    private SchedulerConfig() {
    }

    /** Impersonates the lab service account, same pattern as every other module. */
    static CredentialsProvider newCredentials() throws Exception {
        ImpersonatedCredentials impersonated = ImpersonatedCredentials.create(
                GoogleCredentials.getApplicationDefault(),
                SERVICE_ACCOUNT_EMAIL,
                null,
                List.of("https://www.googleapis.com/auth/cloud-platform"),
                3600);
        return FixedCredentialsProvider.create(impersonated);
    }
}
