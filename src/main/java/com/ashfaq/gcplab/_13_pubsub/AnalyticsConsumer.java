package com.ashfaq.gcplab._13_pubsub;

import com.google.cloud.pubsub.v1.MessageReceiver;

/**
 * Step 4 of 4. Consumer two: the analytics app. It reads ONLY from its own
 * subscription (order-events-analytics-sub).
 *
 * Because it has its own subscription, it gets a full copy of every order.
 * It can be slower, crash, or be switched off for hours without touching the
 * billing app. Its subscription just keeps the messages until it comes back
 * (7 days by default).
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.AnalyticsConsumer
 */
public final class AnalyticsConsumer {

    private AnalyticsConsumer() {
    }

    public static void main(String[] args) throws Exception {
        MessageReceiver receiver = (message, ackReplyConsumer) -> {
            System.out.println("[analytics] recording sale " + message.getData().toStringUtf8());
            ackReplyConsumer.ack();
        };
        SubscriptionListener.listen(PubSubConfig.ANALYTICS_SUB, receiver);
    }
}
