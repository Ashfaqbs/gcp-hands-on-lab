package com.ashfaq.gcplab._16_workflows;

import com.google.cloud.workflows.executions.v1.Execution;
import com.google.cloud.workflows.executions.v1.ExecutionsClient;
import com.google.cloud.workflows.executions.v1.ExecutionsSettings;
import com.google.cloud.workflows.executions.v1.WorkflowName;

/**
 * Step 2. Triggers one execution (one run) of the deployed workflow, then
 * polls until it reaches a terminal state.
 *
 * This is the same batch-vs-streaming split as Dataflow: an execution runs
 * its steps once and reaches SUCCEEDED or FAILED - it behaves like a batch
 * job. That is exactly why Workflows can chain on "the previous step
 * succeeded" where a streaming Dataflow job can't - see this module's
 * README for the full explanation.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._16_workflows.WorkflowRunDemo
 */
public final class WorkflowRunDemo {

    private WorkflowRunDemo() {
    }

    public static void main(String[] args) throws Exception {
        try (ExecutionsClient client = ExecutionsClient.create(
                ExecutionsSettings.newBuilder()
                        .setCredentialsProvider(WorkflowConfig.newCredentials())
                        .build())) {
            WorkflowName workflowName = WorkflowName.of(
                    WorkflowConfig.PROJECT_ID, WorkflowConfig.LOCATION, WorkflowConfig.WORKFLOW_ID);

            Execution execution = client.createExecution(workflowName, Execution.newBuilder().build());
            System.out.println("Execution started: " + execution.getName());

            Execution.State state = execution.getState();
            while (state == Execution.State.ACTIVE) {
                Thread.sleep(2000);
                execution = client.getExecution(execution.getName());
                state = execution.getState();
            }

            System.out.println("Execution finished with state: " + state);
            if (state == Execution.State.SUCCEEDED) {
                System.out.println("Result: " + execution.getResult());
            } else {
                System.out.println("Error: " + execution.getError());
            }
        }
    }
}
