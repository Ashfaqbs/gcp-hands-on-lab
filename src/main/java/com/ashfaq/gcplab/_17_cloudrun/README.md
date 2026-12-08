# Module 17 - Cloud Run

This module is a plain-English FAQ, same style as Modules 13-16. Each question is one thing we talked through to get this right, with the answer and an Amazon analogy.

## Part 1 - The big picture

### Q: What is Cloud Run in one line?

A way to run a container without ever managing the machine it runs on. You hand over a container image, Cloud Run decides where it runs and how many copies to run, including scaling down to zero when nothing's using it.

### Q: Service vs Job - what's the difference?

- **Cloud Run service**: stays running, answers HTTP requests. Built for "something is always listening."
- **Cloud Run Job**: a standalone piece of code that starts, does its work, and exits - no HTTP server, no listening, no staying alive. This is `EmployeeSyncJob` in this module: read some rows, write them somewhere else, print a summary, done.

### Q: Is Cloud Run basically GKE but for smaller/batch workloads?

No - that was the one correction worth making explicit. The difference isn't size. It's **who manages the cluster**:

- **GKE**: you get a Kubernetes cluster. You (or your config) decide node pools, machine types, networking, storage, autoscaling rules. Full control, full responsibility. It can run anything - web apps, batch jobs, daemons, stateful databases, service meshes.
- **Cloud Run**: you never see a cluster. You hand over a container; GCP picks the machine. In exchange, it's more constrained - no custom networking tricks, no sidecar patterns, and Jobs specifically have a maximum execution time (so a job that needs to run for days doesn't belong here).

Amazon analogy: GKE is leasing the whole warehouse and hiring your own facilities crew - you decide the dock layout, the power, everything, and it can hold anything you put in it. Cloud Run is renting a floor in a serviced office building - you show up with your stuff (the container), the building handles power/AC/elevators, and your floor shrinks to nothing when no one's there and grows back when people show up.

### Q: What scenarios is a Cloud Run Job actually for?

Any standalone task with a clear start, do-the-work, finish shape:

- A batch data sync or migration (this module's example: Postgres to MongoDB).
- A one-off or scheduled script - the thing Cloud Scheduler's HTTP target can trigger, or `gcloud run jobs execute` runs directly.
- A nightly report, a cleanup task, a data backfill.

Not a fit for: anything that needs to run continuously or indefinitely (that's a Cloud Run service, GKE, or Compute Engine), or anything that exceeds the job's maximum execution time limit.

### Q: Where does this sit in everything we've covered?

    Scheduler = alarm clock (when)
    Pub/Sub   = mailbox (where messages wait)
    Dataflow  = auto-scaled sorting line (bulk data processing)
    Workflows = shift supervisor (calls services in order)
    Cloud Run = one of "the houses" - a concrete answer to "where does my
                code actually run," in the same category as GKE or Compute
                Engine, except GCP manages the machine for you.

Scheduler's HTTP target, a Workflows step, or a Pub/Sub consumer can all point at a Cloud Run service or trigger a Cloud Run Job - it's a destination the earlier modules can call into.

## Part 2 - Warnings and cost

- Jobs have a maximum execution time - check the current limit before relying on a job for something long-running.
- A job can be retried (by Cloud Run itself, or by whatever triggered it) - write it so running it twice is safe. `EmployeeSyncJob` upserts by `employeeId` instead of always inserting, for exactly this reason.
- Scale-to-zero means a cold start: the first run after idle time takes longer while a new instance spins up. Not usually a problem for a batch job, worth knowing for a service.
- `MONGODB_URI` and `DB_PASSWORD` are read from environment variables here for a local demo - for a real deployment, put them in Secret Manager and mount them as secrets, not plain environment variables on the job's config.
- The job's own runtime service account needs its own permissions to reach Cloud SQL and whatever else it touches - same "the identity that deploys isn't the identity that runs" point from Module 16's Workflows README.
- Cost: billed only while actually running (CPU/memory for the execution's duration), not while idle - check the pricing page before relying on this figure.

## The code in this module

1. `EmployeeSyncJob` - reads every row from the `employees` table (_04_cloudsql's table) and upserts each into a `employees` collection in MongoDB. Runs once, prints a count, exits.
2. `Dockerfile` - packages this whole repo and runs `EmployeeSyncJob` as the container's entrypoint - this is the image you'd actually hand to Cloud Run.

Run locally first (needs `DB_PASSWORD` and `MONGODB_URI` set):

    mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._17_cloudrun.EmployeeSyncJob

Once there's a real project, building and deploying as an actual Cloud Run Job looks like (commands from memory - verify flags against current `gcloud` docs before running):

    docker build -f src/main/java/com/ashfaq/gcplab/_17_cloudrun/Dockerfile -t employee-sync-job .
    docker tag employee-sync-job us-central1-docker.pkg.dev/<PROJECT_ID>/<REPO>/employee-sync-job
    docker push us-central1-docker.pkg.dev/<PROJECT_ID>/<REPO>/employee-sync-job

    gcloud run jobs create employee-sync-job \
      --image=us-central1-docker.pkg.dev/<PROJECT_ID>/<REPO>/employee-sync-job \
      --region=us-central1 \
      --set-secrets=DB_PASSWORD=db-password:latest,MONGODB_URI=mongodb-uri:latest

    gcloud run jobs execute employee-sync-job --region=us-central1

This code has not been run yet, because it needs a project with billing, Artifact Registry for the image, and a real MongoDB instance to connect to.
