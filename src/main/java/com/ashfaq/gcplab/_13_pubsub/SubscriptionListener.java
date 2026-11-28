package com.ashfaq.gcplab._13_pubsub;

import com.google.cloud.pubsub.v1.MessageReceiver;
import com.google.cloud.pubsub.v1.Subscriber;
import com.google.pubsub.v1.SubscriptionName;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Small helper both consumers use: starts listening on one subscription and
 * stops after a fixed time, so a demo never keeps running by accident.
 *
 * The Subscriber opens a streaming pull connection. Pub/Sub pushes messages
 * down that connection, and the receiver is called once per message. The
 * receiver MUST call ack() or nack(); otherwise the message comes back after
 * the ack deadline.
 *
 * If you start the same consumer class twice (two pods), both listen on the
 * same subscription and Pub/Sub splits the messages between them.
 */
final class SubscriptionListener {

    private static final long LISTEN_SECONDS = 60;

    private SubscriptionListener() {
    }

    static void listen(SubscriptionName subscription, MessageReceiver receiver) throws Exception {
        Subscriber subscriber = Subscriber.newBuilder(subscription.toString(), receiver)
                .setCredentialsProvider(PubSubConfig.newCredentials())
                .build();
        subscriber.startAsync().awaitRunning();
        System.out.println("Listening on " + subscription.getSubscription()
                + " for " + LISTEN_SECONDS + " seconds...");
        try {
            subscriber.awaitTerminated(LISTEN_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException expected) {
            // Time is up: stop cleanly. Messages already acked stay acked.
            subscriber.stopAsync().awaitTerminated();
        }
    }
}
