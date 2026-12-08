package com.ashfaq.gcplab._16_workflows;

import com.google.cloud.workflows.v1.WorkflowName;
import com.google.cloud.workflows.v1.WorkflowsClient;
import com.google.cloud.workflows.v1.WorkflowsSettings;

/**
 * Cleanup. Deletes the workflow definition. A deployed definition with no
 * executions costs nothing by itself, but delete it anyway when done so
 * it doesn't linger as a stray resource.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._16_workflows.WorkflowTeardown
 */
public final class WorkflowTeardown {

    private WorkflowTeardown() {
    }

    public static void main(String[] args) throws Exception {
        try (WorkflowsClient client = WorkflowsClient.create(
                WorkflowsSettings.newBuilder()
                        .setCredentialsProvider(WorkflowConfig.newCredentials())
                        .build())) {
            client.deleteWorkflowAsync(
                    WorkflowName.of(WorkflowConfig.PROJECT_ID, WorkflowConfig.LOCATION, WorkflowConfig.WORKFLOW_ID)
            ).get();
            System.out.println("Workflow deleted: " + WorkflowConfig.WORKFLOW_ID);
        }
    }
}
