package com.ashfaq.gcplab._16_workflows;

import com.google.cloud.workflows.v1.LocationName;
import com.google.cloud.workflows.v1.Workflow;
import com.google.cloud.workflows.v1.WorkflowsClient;
import com.google.cloud.workflows.v1.WorkflowsSettings;

/**
 * Step 1. Deploys (creates) the workflow definition below. Deploying only
 * registers the steps with the service - it does not run anything yet.
 * See WorkflowRunDemo for actually triggering one execution of it.
 *
 * What this workflow does, end to end: run a BigQuery query job, then
 * branch on whether it errored - publish a success or failure message to
 * the order-events Pub/Sub topic from Module 13 (_13_pubsub). It calls two
 * different GCP services, in order, reacting to the first one's result -
 * exactly the "connect other services end-to-end" idea from our
 * discussion. GOOGLE_CLOUD_PROJECT_ID is a built-in variable Workflows
 * fills in on its own - it does not need to be passed in.
 *
 * Function names in the YAML below (base64.encode, text.encode_to_bytes)
 * are from memory - verify them against the current Workflows standard
 * library reference before deploying this for real.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._16_workflows.WorkflowSetup
 */
public final class WorkflowSetup {

    private static final String WORKFLOW_SOURCE = """
            main:
              steps:
                - runQuery:
                    call: googleapis.bigquery.v2.jobs.insert
                    args:
                      projectId: ${sys.get_env("GOOGLE_CLOUD_PROJECT_ID")}
                      body:
                        configuration:
                          query:
                            query: "SELECT 1 AS probe"
                            useLegacySql: false
                    result: queryResult
                - checkStatus:
                    switch:
                      - condition: ${queryResult.status.errorResult == null}
                        next: publishSuccess
                    next: publishFailure
                - publishSuccess:
                    call: googleapis.pubsub.v1.projects.topics.publish
                    args:
                      topic: ${"projects/" + sys.get_env("GOOGLE_CLOUD_PROJECT_ID") + "/topics/order-events"}
                      body:
                        messages:
                          - data: ${base64.encode(text.encode_to_bytes("workflow-query-success"))}
                    next: end
                - publishFailure:
                    call: googleapis.pubsub.v1.projects.topics.publish
                    args:
                      topic: ${"projects/" + sys.get_env("GOOGLE_CLOUD_PROJECT_ID") + "/topics/order-events"}
                      body:
                        messages:
                          - data: ${base64.encode(text.encode_to_bytes("workflow-query-failure"))}
            """;

    private WorkflowSetup() {
    }

    public static void main(String[] args) throws Exception {
        try (WorkflowsClient client = WorkflowsClient.create(
                WorkflowsSettings.newBuilder()
                        .setCredentialsProvider(WorkflowConfig.newCredentials())
                        .build())) {
            Workflow workflow = Workflow.newBuilder()
                    .setSourceContents(WORKFLOW_SOURCE)
                    .build();
            Workflow created = client.createWorkflowAsync(
                    LocationName.of(WorkflowConfig.PROJECT_ID, WorkflowConfig.LOCATION),
                    workflow,
                    WorkflowConfig.WORKFLOW_ID).get();
            System.out.println("Workflow deployed: " + created.getName());
        }
    }
}
