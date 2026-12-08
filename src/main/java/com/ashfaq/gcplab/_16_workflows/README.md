# Module 16 - Workflows

This module is a plain-English FAQ, same style as Modules 13-15. Each question is one thing that confused me, with the answer and an Amazon analogy.

## Part 1 - The big picture

### Q: What is Workflows in one line?

A service that calls other services in order, reacting to each one's result - it does no processing itself, only calls and decisions.

Amazon analogy, continuing the series:

    Scheduler = alarm clock (when)
    Pub/Sub   = mailbox (where messages wait)
    Dataflow  = the warehouse's auto-scaled sorting line (how volume gets processed)
    Workflows = the shift supervisor with a checklist - "tell the sorting
                line to start, wait for it to report done, if it succeeded
                tell the next department to start, if it failed page
                someone." The supervisor does no sorting themselves.

### Q: What can a workflow step call?

- **Built-in GCP connectors**: typed, pre-wired calls to common services - BigQuery (run a query job), Pub/Sub (publish), Cloud Functions, Cloud Run, Compute Engine, Cloud SQL Admin, Firestore, Dataflow (see the correction below), and more. These handle auth for you automatically.
- **Any other Google Cloud API**: even without a dedicated connector, Workflows can call any `*.googleapis.com` endpoint generically, still with automatic auth to that domain.
- **Any HTTPS endpoint**: your own Cloud Run service, a third-party API, anything reachable over HTTP - auth has to be set up explicitly here (OAuth2, OIDC token, or an API key), since it's not a Google API.

### Q: What control-flow is available between steps?

- **switch/condition**: branch to a different next step based on an expression (the if/else of a workflow).
- **try/except**: catch a failed call and run different steps instead of the whole execution failing.
- **retry**: automatic retry policies on a step, including Workflows' built-in default retry for transient errors.
- **parallel branches**: run several steps at the same time, join once they all finish.
- **sub-workflows**: a named, reusable block of steps you can call from multiple places in the same definition, like a function.

### Q: Your example - Dataflow job, then BigQuery - does that work as described?

Mostly, with one correction on the Dataflow side. Workflows' built-in Dataflow connector launches a **Dataflow template** (Classic or Flex) - a pre-packaged, parameterized job. It does not launch an arbitrary custom Beam program the way you'd run `OrderTotalsPipeline.main()` yourself. To chain Workflows off our actual Module 15 pipeline, you'd either:

- package that pipeline as a Flex Template first, or
- have Workflows call a small Cloud Function or Cloud Run service that in turn submits the pipeline, and poll that instead.

This module's own demo sidesteps that by chaining two services that already work with Workflows' built-in connectors directly: run a BigQuery query, then branch and publish to the Pub/Sub topic from Module 13 depending on whether the query errored.

### Q: We said streaming jobs can't be chained on "success" - is that exactly right?

Close, with one precision. You CAN check a streaming job's current state at any time via the API (same as `DataflowJobControl`'s `list` command shows). What you can't get is a natural "it finished successfully" signal - a streaming job's only terminal states are ones you force (`cancel`, `drain`) or an unexpected `FAILED` if it crashes. It never reaches "done, successfully, on its own" the way a batch job or a workflow execution does. So "on success, call the next service" has nothing to trigger off of for a streaming job - there's no success event, only "still running" or "something went wrong."

A workflow execution itself, by contrast, is always batch-shaped: it runs its steps once and reaches `SUCCEEDED` or `FAILED` - that's what `WorkflowRunDemo` polls for.

## Part 2 - Running one

### Q: How do create/run/delete map to the client library?

- **Create/deploy**: `WorkflowsClient.createWorkflowAsync(...)` - registers the YAML/JSON source as a named workflow definition. Nothing runs yet.
- **Run (trigger an execution)**: a *different* client, `ExecutionsClient.createExecution(...)` - this is the actual "go" button, same split as Scheduler's "job definition" vs "it fired."
- **Check on a run**: `ExecutionsClient.getExecution(...)`, polled until the state leaves `ACTIVE`.
- **Delete**: `WorkflowsClient.deleteWorkflowAsync(...)` - removes the definition. Past executions' history isn't deleted by this.

### Q: Whose permissions does a step run with?

Not necessarily the identity that deployed the workflow. Each workflow has its own runtime service account (set at creation, defaults to the project's Compute Engine default service account if you don't pick one). That service account is the one that needs `bigquery.jobUser` to run the query step and `pubsub.publisher` on `order-events` to publish - separate from whatever identity ran `WorkflowSetup`. Forgetting this is a common way a deployed workflow fails every execution with a permissions error that has nothing to do with the account that deployed it.

## Part 3 - Warnings and cost

- A workflow definition sitting idle, with no executions, costs nothing by itself. Cost is per execution: internal steps (free up to a monthly allowance) and external HTTP/connector calls (a small per-call price after a free allowance). Check the pricing page before relying on this figure.
- An execution that loops or retries aggressively against a failing downstream service can rack up calls fast - set sane retry limits, don't rely on defaults blindly.
- The step function names used in this module's YAML (`base64.encode`, `text.encode_to_bytes`) are from memory - verify them against the current Workflows standard library reference before deploying.

## The code in this module

This reuses the order-events topic from Module 13, so run that module's `OrderEventsSetup` first.

1. `WorkflowSetup` deploys a workflow that runs a BigQuery query, then publishes a success or failure message to `order-events`.
2. `WorkflowRunDemo` triggers one execution and polls it to a terminal state, printing the result or error.
3. `WorkflowTeardown` deletes the workflow definition.

This code has not been run yet, because it needs a project with billing. All run commands use this form:

    mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._16_workflows.<ClassName>
