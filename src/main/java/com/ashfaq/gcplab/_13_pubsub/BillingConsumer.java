package com.ashfaq.gcplab._13_pubsub;

import com.google.cloud.pubsub.v1.MessageReceiver;

/**
 * Step 3 of 4. Consumer one: the billing app. It reads ONLY from its own
 * subscription (order-events-billing-sub), never from the topic.
 *
 * Billing is strict: if processing fails it calls nack(), so Pub/Sub sends the
 * message again. That is safe only because the work is idempotent in a real
 * app (charging the same orderId twice must be ignored), since delivery is
 * at-least-once and a message can arrive more than once.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.BillingConsumer
 */
public final class BillingConsumer {

    private BillingConsumer() {
    }

    public static void main(String[] args) throws Exception {
        MessageReceiver receiver = (message, ackReplyConsumer) -> {
            String order = message.getData().toStringUtf8();
            try {
                System.out.println("[billing] charging customer for " + order
                        + " (event " + message.getAttributesOrDefault("eventType", "?") + ")");
                ackReplyConsumer.ack();
            } catch (RuntimeException e) {
                System.out.println("[billing] failed, will be redelivered: " + e.getMessage());
                ackReplyConsumer.nack();
            }
        };
        SubscriptionListener.listen(PubSubConfig.BILLING_SUB, receiver);
    }
}
