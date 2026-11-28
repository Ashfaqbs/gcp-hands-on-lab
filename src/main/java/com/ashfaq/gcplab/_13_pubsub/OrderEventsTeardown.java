package com.ashfaq.gcplab._13_pubsub;

import com.google.api.gax.core.CredentialsProvider;
import com.google.cloud.pubsub.v1.SubscriptionAdminClient;
import com.google.cloud.pubsub.v1.SubscriptionAdminSettings;
import com.google.cloud.pubsub.v1.TopicAdminClient;
import com.google.cloud.pubsub.v1.TopicAdminSettings;

/**
 * Cleanup. Deletes both subscriptions and then the topic. Run it when you
 * finish, because an unused subscription keeps storing messages.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.OrderEventsTeardown
 */
public final class OrderEventsTeardown {

    private OrderEventsTeardown() {
    }

    public static void main(String[] args) throws Exception {
        CredentialsProvider credentials = PubSubConfig.newCredentials();
        try (TopicAdminClient topics = TopicAdminClient.create(
                     TopicAdminSettings.newBuilder().setCredentialsProvider(credentials).build());
             SubscriptionAdminClient subscriptions = SubscriptionAdminClient.create(
                     SubscriptionAdminSettings.newBuilder().setCredentialsProvider(credentials).build())) {
            subscriptions.deleteSubscription(PubSubConfig.BILLING_SUB);
            System.out.println("Subscription deleted: " + PubSubConfig.BILLING_SUB.getSubscription());
            subscriptions.deleteSubscription(PubSubConfig.ANALYTICS_SUB);
            System.out.println("Subscription deleted: " + PubSubConfig.ANALYTICS_SUB.getSubscription());
            topics.deleteTopic(PubSubConfig.ORDER_TOPIC);
            System.out.println("Topic deleted: " + PubSubConfig.ORDER_TOPIC.getTopic());
        }
    }
}
