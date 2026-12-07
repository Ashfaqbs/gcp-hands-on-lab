# Module 15 - Dataflow

This module is a plain-English FAQ, same style as Modules 13 and 14. Each question is one thing that confused me, with the answer and an Amazon analogy.

## Part 1 - The big picture

### Q: What is Dataflow in one line?

A fully managed way to run an Apache Beam pipeline. Beam is the programming model (how you write "read, transform, write" code). Dataflow is one engine that can execute that code - GCP's own, autoscaled, no cluster to manage.

### Q: Is Dataflow the same thing as Apache Beam?

No. Beam is the API/recipe format. The thing that actually runs it is called a "runner." Beam supports several runners - FlinkRunner, SparkRunner, DirectRunner (local testing), and DataflowRunner. Same pipeline code, different runner.

    Beam pipeline code      = the recipe
    FlinkRunner/SparkRunner  = self-managed kitchens, you run the cluster
    DataflowRunner           = GCP's fully-staffed-on-demand kitchen - it
                                hires more workers when load spikes, sends
                                them home when it's quiet, you manage none
                                of the kitchen itself

### Q: So this module's pipeline could run on Flink or Spark instead?

Yes, with zero changes to the pipeline code - only the runner dependency and a couple of pipeline options change. This module picks DataflowRunner because that's the point of learning GCP: no cluster to stand up or patch.

### Q: What does "streaming" mean here, and why does this pipeline set it?

Kafka is an unbounded source - messages keep arriving forever, there's no "end" to read to. A pipeline reading from Kafka has to run as a streaming job (continuously, forever, until stopped), not a batch job (reads a fixed input, finishes, exits). `OrderTotalsPipeline` sets `options.setStreaming(true)` because of this - leaving it off and still reading Kafka would be a mismatch.

## Part 2 - Starting, stopping, and the "pause" correction

### Q: How do I start a job?

There is no separate "create job" call the way Scheduler had `SchedulerJobSetup` or Pub/Sub had `OrderEventsSetup`. Submitting the pipeline - running `OrderTotalsPipeline.main()` - IS what creates the Dataflow job. The Beam SDK packages the code, stages it to the bucket in `DataflowConfig.STAGING_BUCKET`, and tells the Dataflow service to start running it.

### Q: How do I pause a job?

You can't. This was the one correction to what I originally thought - Dataflow jobs don't have a pause/resume like Cloud Scheduler jobs do. A streaming job only has two ways to stop:

- **cancel**: stops immediately. Anything mid-pipeline (read from Kafka but not yet written to Postgres) is dropped.
- **drain**: stops pulling new input from Kafka, finishes processing whatever's already in flight, writes it to Postgres, then stops cleanly.

Always prefer drain over cancel for anything that matters - cancel can lose data that was already read but not yet written.

### Q: How do I stop/drain a job then?

Through the Console, `gcloud dataflow jobs cancel|drain <job-id>`, or the client library - `DataflowJobControl` in this module uses the REST API directly to list jobs and request `JOB_STATE_CANCELLED` or `JOB_STATE_DRAINED`.

### Q: Batch jobs work differently, right?

Right. A batch job (fixed input, like a file in GCS) reads everything, finishes, and exits on its own - nothing to stop. Pause/drain/cancel questions only apply to a streaming job, which runs forever by design until something tells it to stop.

## Part 3 - Warnings and cost

- A streaming job left running keeps its workers up and keeps billing, forever, until you cancel or drain it. There is no "it'll stop on its own" for a Kafka source. Stop the demo job when done.
- The staging bucket (`DataflowConfig.STAGING_BUCKET`) must exist before the first run, or pipeline submission fails immediately. Create it the same way _03_storage creates any bucket.
- The `order_totals` table must exist in Postgres before the pipeline runs - JdbcIO doesn't create tables, it only inserts into one that's already there. See the CREATE TABLE statement in `OrderTotalsPipeline`'s javadoc.
- Workers need outbound network access to reach the Kafka bootstrap servers - if Kafka is on a VM with no public IP and Dataflow workers are on a different VPC, the pipeline will sit there unable to connect, with no obvious error at submission time.
- Cost: Dataflow bills per worker-second (vCPU, memory, and storage used by the job's autoscaled workers), on top of a per-job price. Check the pricing page before relying on this figure - a streaming job accumulates cost every minute it's running, not just when messages arrive.

## The code in this module

1. `OrderTotalsPipeline` - reads `"orderId,amount"` messages from a Kafka topic, computes an 18% tax and total, writes the result to the `order_totals` Postgres table. Submitting this (running its main) is what creates the Dataflow job.
2. `DataflowJobControl` - lists running jobs, and requests `drain` or `cancel` on one by job ID.

This code has not been run yet, because it needs a project with billing, a reachable Kafka cluster, and a Postgres instance. All run commands use this form:

    mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._15_dataflow.<ClassName>

`DataflowJobControl` additionally takes CLI args, passed via `-Dexec.args="..."` - see its javadoc for the exact commands.
