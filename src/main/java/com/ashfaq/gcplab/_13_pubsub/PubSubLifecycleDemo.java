package com.ashfaq.gcplab._13_pubsub;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ImpersonatedCredentials;
import com.google.cloud.pubsub.v1.Publisher;
import com.google.cloud.pubsub.v1.SubscriptionAdminClient;
import com.google.cloud.pubsub.v1.SubscriptionAdminSettings;
import com.google.cloud.pubsub.v1.TopicAdminClient;
import com.google.cloud.pubsub.v1.TopicAdminSettings;
import com.google.cloud.pubsub.v1.stub.GrpcSubscriberStub;
import com.google.cloud.pubsub.v1.stub.SubscriberStub;
import com.google.cloud.pubsub.v1.stub.SubscriberStubSettings;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.AcknowledgeRequest;
import com.google.pubsub.v1.ModifyAckDeadlineRequest;
import com.google.pubsub.v1.PubsubMessage;
import com.google.pubsub.v1.PullRequest;
import com.google.pubsub.v1.PullResponse;
import com.google.pubsub.v1.PushConfig;
import com.google.pubsub.v1.ReceivedMessage;
import com.google.pubsub.v1.SubscriptionName;
import com.google.pubsub.v1.TopicName;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole Pub/Sub lifecycle in one run, with two checks of key behaviour:
 *
 *   1. create topic and a subscription "early-sub"
 *   2. publish click-1
 *   3. create a second subscription "late-sub" AFTER click-1 was published
 *   4. publish click-2
 *   5. pull from early-sub: gets click-1 and click-2
 *   6. pull from late-sub: gets click-2 only (click-1 never reaches it)
 *   7. redelivery: pull click-2 from early-sub, do not ack (nack it), pull
 *      again and see the same message once more, then ack it
 *   8. delete subscriptions and topic
 *
 * It uses a throwaway topic name, and a finally block deletes everything
 * even if a step fails, so nothing is left behind to bill.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.PubSubLifecycleDemo
 */
public final class PubSubLifecycleDemo {

    private static final String PROJECT_ID = "project-3d2fd1eb-6dd8-40b6-958";
    private static final String SERVICE_ACCOUNT_EMAIL =
            "backend-dev-sa@" + PROJECT_ID + ".iam.gserviceaccount.com";
    private static final TopicName TOPIC = TopicName.of(PROJECT_ID, "lifecycle-demo-clicks");
    private static final SubscriptionName EARLY_SUB = SubscriptionName.of(PROJECT_ID, "lifecycle-demo-early-sub");
    private static final SubscriptionName LATE_SUB = SubscriptionName.of(PROJECT_ID, "lifecycle-demo-late-sub");
    private static final int ACK_DEADLINE_SECONDS = 10;
    private static final int MAX_PULL_ATTEMPTS = 5;

    private PubSubLifecycleDemo() {
    }

    public static void main(String[] args) throws Exception {
        CredentialsProvider credentials = newCredentials();
        try (TopicAdminClient topics = TopicAdminClient.create(
                     TopicAdminSettings.newBuilder().setCredentialsProvider(credentials).build());
             SubscriptionAdminClient subscriptions = SubscriptionAdminClient.create(
                     SubscriptionAdminSettings.newBuilder().setCredentialsProvider(credentials).build());
             SubscriberStub subscriber = GrpcSubscriberStub.create(
                     SubscriberStubSettings.newBuilder().setCredentialsProvider(credentials).build())) {
            try {
                run(credentials, topics, subscriptions, subscriber);
            } finally {
                cleanup(topics, subscriptions);
            }
        }
    }

    private static void run(CredentialsProvider credentials, TopicAdminClient topics,
                            SubscriptionAdminClient subscriptions, SubscriberStub subscriber) throws Exception {
        topics.createTopic(TOPIC);
        System.out.println("1. Topic created: " + TOPIC.getTopic());
        subscriptions.createSubscription(EARLY_SUB, TOPIC, PushConfig.getDefaultInstance(), ACK_DEADLINE_SECONDS);
        System.out.println("   Subscription created: " + EARLY_SUB.getSubscription());

        Publisher publisher = Publisher.newBuilder(TOPIC).setCredentialsProvider(credentials).build();
        try {
            publish(publisher, "click-1");
            subscriptions.createSubscription(LATE_SUB, TOPIC, PushConfig.getDefaultInstance(), ACK_DEADLINE_SECONDS);
            System.out.println("3. Subscription created AFTER click-1: " + LATE_SUB.getSubscription());
            publish(publisher, "click-2");
        } finally {
            publisher.shutdown();
        }

        List<String> early = pullAndAckAll(subscriber, EARLY_SUB, 2);
        System.out.println("5. early-sub received: " + early);
        List<String> late = pullAndAckAll(subscriber, LATE_SUB, 1);
        System.out.println("6. late-sub received: " + late + " (click-1 never reached it)");
        redeliveryCheck(credentials, subscriber);
    }

    /** Pulls a message, nacks it (as if the consumer crashed), pulls again, then acks. */
    private static void redeliveryCheck(CredentialsProvider credentials, SubscriberStub subscriber) throws Exception {
        Publisher publisher = Publisher.newBuilder(TOPIC).setCredentialsProvider(credentials).build();
        try {
            publish(publisher, "click-3");
        } finally {
            publisher.shutdown();
        }
        ReceivedMessage first = pullOne(subscriber, EARLY_SUB);
        System.out.println("7. First delivery: " + first.getMessage().getData().toStringUtf8()
                + " (not acked, ack deadline set to 0)");
        subscriber.modifyAckDeadlineCallable().call(ModifyAckDeadlineRequest.newBuilder()
                .setSubscription(EARLY_SUB.toString())
                .addAckIds(first.getAckId())
                .setAckDeadlineSeconds(0)
                .build());
        ReceivedMessage second = pullOne(subscriber, EARLY_SUB);
        System.out.println("   Second delivery: " + second.getMessage().getData().toStringUtf8()
                + " (same message again, same id: "
                + first.getMessage().getMessageId().equals(second.getMessage().getMessageId()) + ")");
        subscriber.acknowledgeCallable().call(AcknowledgeRequest.newBuilder()
                .setSubscription(EARLY_SUB.toString())
                .addAckIds(second.getAckId())
                .build());
        System.out.println("   Acked. It will not come again.");
    }

    private static ReceivedMessage pullOne(SubscriberStub subscriber, SubscriptionName subscription) {
        for (int attempt = 0; attempt < MAX_PULL_ATTEMPTS; attempt++) {
            PullResponse response = subscriber.pullCallable().call(PullRequest.newBuilder()
                    .setSubscription(subscription.toString())
                    .setMaxMessages(1)
                    .build());
            if (response.getReceivedMessagesCount() > 0) {
                return response.getReceivedMessages(0);
            }
        }
        throw new IllegalStateException("No message arrived on " + subscription.getSubscription());
    }

    private static void publish(Publisher publisher, String text) throws Exception {
        PubsubMessage message = PubsubMessage.newBuilder().setData(ByteString.copyFromUtf8(text)).build();
        String messageId = publisher.publish(message).get();
        System.out.println("2/4. Published " + text + " (message id " + messageId + ")");
    }

    /** Pulls until the expected number of messages arrived, acks them, returns their text. */
    private static List<String> pullAndAckAll(SubscriberStub subscriber, SubscriptionName subscription,
                                              int expected) {
        List<String> received = new ArrayList<>();
        for (int attempt = 0; attempt < MAX_PULL_ATTEMPTS && received.size() < expected; attempt++) {
            PullResponse response = subscriber.pullCallable().call(PullRequest.newBuilder()
                    .setSubscription(subscription.toString())
                    .setMaxMessages(10)
                    .build());
            List<String> ackIds = new ArrayList<>();
            for (ReceivedMessage message : response.getReceivedMessagesList()) {
                received.add(message.getMessage().getData().toStringUtf8());
                ackIds.add(message.getAckId());
            }
            if (!ackIds.isEmpty()) {
                subscriber.acknowledgeCallable().call(AcknowledgeRequest.newBuilder()
                        .setSubscription(subscription.toString())
                        .addAllAckIds(ackIds)
                        .build());
            }
        }
        received.sort(String::compareTo);
        return received;
    }

    private static CredentialsProvider newCredentials() throws Exception {
        ImpersonatedCredentials impersonated = ImpersonatedCredentials.create(
                GoogleCredentials.getApplicationDefault(),
                SERVICE_ACCOUNT_EMAIL,
                null,
                List.of("https://www.googleapis.com/auth/cloud-platform"),
                600);
        return FixedCredentialsProvider.create(impersonated);
    }

    private static void cleanup(TopicAdminClient topics, SubscriptionAdminClient subscriptions) {
        deleteQuietly("8. Subscription deleted: " + EARLY_SUB.getSubscription(),
                () -> subscriptions.deleteSubscription(EARLY_SUB));
        deleteQuietly("   Subscription deleted: " + LATE_SUB.getSubscription(),
                () -> subscriptions.deleteSubscription(LATE_SUB));
        deleteQuietly("   Topic deleted: " + TOPIC.getTopic(), () -> topics.deleteTopic(TOPIC));
    }

    private static void deleteQuietly(String successMessage, Runnable deletion) {
        try {
            deletion.run();
            System.out.println(successMessage);
        } catch (RuntimeException e) {
            System.out.println("   Delete skipped (" + e.getClass().getSimpleName() + "): " + e.getMessage());
        }
    }
}
