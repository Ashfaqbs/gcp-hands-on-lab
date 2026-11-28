package com.ashfaq.gcplab._13_pubsub;

import com.google.api.gax.core.CredentialsProvider;
import com.google.cloud.pubsub.v1.SubscriptionAdminClient;
import com.google.cloud.pubsub.v1.SubscriptionAdminSettings;
import com.google.cloud.pubsub.v1.TopicAdminClient;
import com.google.cloud.pubsub.v1.TopicAdminSettings;
import com.google.pubsub.v1.PushConfig;
import com.google.pubsub.v1.SubscriptionName;

/**
 * Step 1 of 4. Creates the topic and the two subscriptions.
 *
 * Run this BEFORE the producer. A subscription only receives messages that
 * are published after it exists, and a topic with no subscriptions drops
 * every message.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.OrderEventsSetup
 *
 * To remove everything afterwards, run OrderEventsTeardown.
 */
public final class OrderEventsSetup {

    private OrderEventsSetup() {
    }

    public static void main(String[] args) throws Exception {
        CredentialsProvider credentials = PubSubConfig.newCredentials();
        try (TopicAdminClient topics = TopicAdminClient.create(
                     TopicAdminSettings.newBuilder().setCredentialsProvider(credentials).build());
             SubscriptionAdminClient subscriptions = SubscriptionAdminClient.create(
                     SubscriptionAdminSettings.newBuilder().setCredentialsProvider(credentials).build())) {
            topics.createTopic(PubSubConfig.ORDER_TOPIC);
            System.out.println("Topic created: " + PubSubConfig.ORDER_TOPIC.getTopic());
            createSubscription(subscriptions, PubSubConfig.BILLING_SUB);
            createSubscription(subscriptions, PubSubConfig.ANALYTICS_SUB);
        }
    }

    private static void createSubscription(SubscriptionAdminClient subscriptions, SubscriptionName name) {
        subscriptions.createSubscription(name, PubSubConfig.ORDER_TOPIC,
                PushConfig.getDefaultInstance(), PubSubConfig.ACK_DEADLINE_SECONDS);
        System.out.println("Subscription created: " + name.getSubscription());
    }
}
