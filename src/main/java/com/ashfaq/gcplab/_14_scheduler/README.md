# Module 14 - Cloud Scheduler

This module is a plain-English FAQ, same style as Module 13. Each question is one thing that confused me, with the answer and an Amazon analogy.

## Part 1 - The big picture

### Q: What is Cloud Scheduler in one line?

A managed cron. You give it a schedule (cron syntax) and a target, and at the right time it fires the target. That's it.

### Q: Does Scheduler run my code?

No. Scheduler holds nothing of mine. It knows a time and an address. When the time comes, it knocks on that address. What happens behind that address is not Scheduler's problem.

Amazon analogy: Scheduler is the alarm clock, not the worker. The alarm rings at 6am. Someone else still has to get up and do the job.

### Q: Then who runs my code?

Whatever I deployed myself: Cloud Run, GKE, a plain VM, or a Pub/Sub topic with my own consumers listening on a subscription. Scheduler only chooses when to knock. I choose where the code that answers the knock actually lives.

    Cloud Scheduler   = the alarm clock (when)
    Cloud Run / GKE   = the house (where the code runs)
    My code           = the worker inside the house (what gets done)

### Q: What can a job's target be?

- **HTTP**: calls a URL directly (my app, a Cloud Run service).
- **Pub/Sub**: publishes a message to a topic.
- **App Engine**: calls an App Engine app (not used in this lab).

### Q: Why go through Pub/Sub instead of calling my app's URL directly?

Because the message waits if my app is down. If Scheduler calls a URL directly and the app is down at 2am, that call just fails. If Scheduler publishes to a topic instead, the message sits in the subscription until the app is back up and pulls it.

    Cloud Scheduler (every night 2am)
            |
            |  publishes "run nightly report"
            v
         TOPIC  ->  report-sub  ->  Report app pods

### Q: Is this an orchestrator, like Airflow?

No. Scheduler fires one thing on a schedule. An orchestrator (Workflows, Cloud Composer, Airflow) runs many steps in order, with branching and retries between steps. If I need "first do X, then Y, then Z", Scheduler can be the trigger that starts that chain, but it is not the chain itself.

### Q: Can a job fire twice?

Rarely, yes. Delivery is at-least-once, the same promise as Pub/Sub. Make whatever the job triggers safe to run twice.

## Part 2 - Managing jobs

### Q: How do I create, pause, resume, or delete a job?

Through the Console, `gcloud scheduler jobs ...`, or the client library (what this module's code uses). All three do the same thing: create, pause, resume, delete, or run-now a job.

### Q: What goes wrong if I get the time zone wrong?

A job set for 2:30am local time can skip or repeat once a year, on the day daylight saving changes. Using UTC avoids this entirely. This module's demo job uses UTC.

### Q: What happens if the target keeps failing?

Scheduler retries a few times, by the job's own retry settings, then gives up and waits for the next scheduled time. A failed job does not get retried forever.

## Part 3 - Warnings and cost

- A job left running keeps firing forever until paused or deleted. Delete the demo job when done (OrderEventsTeardown pattern - see SchedulerJobTeardown).
- If the job's target is a Pub/Sub topic with no subscriptions, every fire is silently dropped, same as any other publish to that topic.
- An HTTP target needs its own auth: Scheduler calls it with a service account's OIDC token, and that service account needs permission on the target.
- A Pub/Sub target needs `roles/pubsub.publisher` on the service account Scheduler uses.
- Cost: I recall a small free allowance (a few jobs per billing account per month), then a small price per job after that. Check the pricing page before relying on this figure.

## The code in this module

This reuses the order-events topic from Module 13, so run that module's OrderEventsSetup first.

1. SchedulerJobSetup creates a job that fires every minute and publishes to order-events.
2. Any of Module 13's consumers (BillingConsumer, AnalyticsConsumer) listening on their subscription will pick up what the job publishes, the same as any other message on that topic.
3. SchedulerJobTeardown deletes the job.

This code has not been run yet, because it needs a project with billing. All run commands use this form:

    mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._14_scheduler.<ClassName>
