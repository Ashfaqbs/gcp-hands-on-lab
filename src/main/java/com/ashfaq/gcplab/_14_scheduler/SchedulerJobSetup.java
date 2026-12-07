package com.ashfaq.gcplab._14_scheduler;

import com.google.cloud.scheduler.v1.CloudSchedulerClient;
import com.google.cloud.scheduler.v1.CloudSchedulerSettings;
import com.google.cloud.scheduler.v1.Job;
import com.google.cloud.scheduler.v1.PubsubTarget;
import com.google.protobuf.ByteString;

/**
 * Step 1. Creates a Cloud Scheduler job that fires every minute and
 * publishes to the order-events topic from Module 13 (_13_pubsub).
 *
 * Scheduler never runs our code. It only knocks: here, that knock is a
 * publish to a Pub/Sub topic. Whatever consumer is listening on a
 * subscription of that topic is the thing that actually does work - see
 * BillingConsumer / AnalyticsConsumer in _13_pubsub.
 *
 * Create the topic first (OrderEventsSetup in _13_pubsub), or this job's
 * knocks will land on a topic that drops every message.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._14_scheduler.SchedulerJobSetup
 */
public final class SchedulerJobSetup {

    private static final String ORDER_EVENTS_TOPIC =
            "projects/" + SchedulerConfig.PROJECT_ID + "/topics/order-events";

    private SchedulerJobSetup() {
    }

    public static void main(String[] args) throws Exception {
        try (CloudSchedulerClient scheduler = CloudSchedulerClient.create(
                CloudSchedulerSettings.newBuilder()
                        .setCredentialsProvider(SchedulerConfig.newCredentials())
                        .build())) {
            Job job = Job.newBuilder()
                    .setName(SchedulerConfig.ORDER_REMINDER_JOB.toString())
                    .setSchedule(SchedulerConfig.SCHEDULE)
                    .setTimeZone(SchedulerConfig.TIME_ZONE)
                    .setPubsubTarget(PubsubTarget.newBuilder()
                            .setTopicName(ORDER_EVENTS_TOPIC)
                            .setData(ByteString.copyFromUtf8("scheduled-order-check"))
                            .build())
                    .build();
            Job created = scheduler.createJob(SchedulerConfig.PARENT, job);
            System.out.println("Job created: " + created.getName());
            System.out.println("Schedule: " + created.getSchedule() + " (" + created.getTimeZone() + ")");
            System.out.println("It will publish to: " + ORDER_EVENTS_TOPIC + " every minute from now on.");
        }
    }
}
