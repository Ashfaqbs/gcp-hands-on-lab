package com.ashfaq.gcplab._13_pubsub;

import com.google.cloud.pubsub.v1.Publisher;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;

import java.util.List;

/**
 * Step 2 of 4. The producer (publisher). It only knows the topic name.
 * It has no idea how many subscriptions exist or who reads them.
 *
 * Each message carries the order as JSON text in the body, plus a small
 * attribute (eventType) that consumers can read without parsing the body.
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.OrderEventsProducer
 */
public final class OrderEventsProducer {

    private static final List<String> ORDERS = List.of(
            "{\"orderId\":\"o-1001\",\"item\":\"Wooden Train\",\"amount\":19.99}",
            "{\"orderId\":\"o-1002\",\"item\":\"Puzzle Box\",\"amount\":12.50}",
            "{\"orderId\":\"o-1003\",\"item\":\"Toy Robot\",\"amount\":34.00}");

    private OrderEventsProducer() {
    }

    public static void main(String[] args) throws Exception {
        Publisher publisher = Publisher.newBuilder(PubSubConfig.ORDER_TOPIC)
                .setCredentialsProvider(PubSubConfig.newCredentials())
                .build();
        try {
            for (String order : ORDERS) {
                PubsubMessage message = PubsubMessage.newBuilder()
                        .setData(ByteString.copyFromUtf8(order))
                        .putAttributes("eventType", "ORDER_PLACED")
                        .build();
                // get() waits until Pub/Sub confirms it stored the message.
                String messageId = publisher.publish(message).get();
                System.out.println("Published " + order + " (message id " + messageId + ")");
            }
        } finally {
            publisher.shutdown();
        }
    }
}
