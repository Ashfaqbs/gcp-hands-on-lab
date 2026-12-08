package com.ashfaq.gcplab._16_workflows;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ImpersonatedCredentials;

import java.util.List;

/**
 * Names and credentials shared by the workflow demo classes.
 *
 * Update PROJECT_ID when you move to a new project. LOCATION is the region
 * the workflow definition lives in.
 */
final class WorkflowConfig {

    static final String PROJECT_ID = "project-3d2fd1eb-6dd8-40b6-958";
    static final String SERVICE_ACCOUNT_EMAIL =
            "backend-dev-sa@" + PROJECT_ID + ".iam.gserviceaccount.com";

    static final String LOCATION = "us-central1";
    static final String WORKFLOW_ID = "order-query-workflow";

    private WorkflowConfig() {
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
