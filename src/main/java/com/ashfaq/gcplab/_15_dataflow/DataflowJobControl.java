package com.ashfaq.gcplab._15_dataflow;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.dataflow.Dataflow;
import com.google.api.services.dataflow.model.Job;
import com.google.api.services.dataflow.model.ListJobsResponse;
import com.google.auth.http.HttpCredentialsAdapter;

import java.util.List;

/**
 * Job control via the Dataflow REST API - the "start/stop/pause" questions
 * for a running pipeline.
 *
 * Important correction: Dataflow has no pause. A streaming job only has two
 * ways to stop:
 *   - cancel: stops immediately. Whatever was mid-pipeline is dropped.
 *   - drain: stops pulling new input, finishes processing what's already
 *     in flight, then stops cleanly. Prefer drain over cancel for a real
 *     pipeline - cancel can lose in-flight data.
 * "Start" isn't a separate call either - submitting the pipeline (see
 * OrderTotalsPipeline.main) IS what creates the job. This class only lists
 * jobs and changes the state of one that's already running.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._15_dataflow.DataflowJobControl -Dexec.args="list"
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._15_dataflow.DataflowJobControl -Dexec.args="drain &lt;job-id&gt;"
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._15_dataflow.DataflowJobControl -Dexec.args="cancel &lt;job-id&gt;"
 */
public final class DataflowJobControl {

    private DataflowJobControl() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("Usage: list | drain <job-id> | cancel <job-id>");
            return;
        }

        Dataflow dataflow = new Dataflow.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(DataflowConfig.newCredentials()))
                .setApplicationName("gcp-learning-lab-dataflow-control")
                .build();

        switch (args[0]) {
            case "list" -> listJobs(dataflow);
            case "drain" -> setState(dataflow, args[1], "JOB_STATE_DRAINED");
            case "cancel" -> setState(dataflow, args[1], "JOB_STATE_CANCELLED");
            default -> System.out.println("Unknown action: " + args[0]);
        }
    }

    private static void listJobs(Dataflow dataflow) throws Exception {
        ListJobsResponse response = dataflow.projects().locations().jobs()
                .list(DataflowConfig.PROJECT_ID, DataflowConfig.REGION)
                .execute();
        List<Job> jobs = response.getJobs();
        if (jobs == null || jobs.isEmpty()) {
            System.out.println("No jobs found in " + DataflowConfig.REGION + ".");
            return;
        }
        for (Job job : jobs) {
            System.out.println(job.getId() + "  " + job.getName() + "  " + job.getCurrentState());
        }
    }

    private static void setState(Dataflow dataflow, String jobId, String newState) throws Exception {
        Job update = new Job().setRequestedState(newState);
        Job result = dataflow.projects().locations().jobs()
                .update(DataflowConfig.PROJECT_ID, DataflowConfig.REGION, jobId, update)
                .execute();
        System.out.println("Job " + jobId + " requested state: " + newState
                + ", current state: " + result.getCurrentState());
    }
}
