# Module 13 - Pub/Sub

This module is a plain-English FAQ. Each question is one thing that confused me, with the answer and an Amazon analogy.

## Part 1 - The big picture

### Q: What is Pub/Sub in one line?

A managed messaging service. A publisher sends a message to a topic, and Google delivers a copy to every subscription on that topic. Consumers read from their subscription.

### Q: Who looks after scaling, backup and servers?

Google does. Pub/Sub is a paid, fully managed service, so we do not run brokers, size a cluster, or manage partitions and offsets.

- Scaling: it grows with the traffic by itself. We add consumer pods, nothing else.
- Durability: messages are stored on Google's side, replicated across zones, until a consumer acks them. Unacked messages are kept for 7 days by default (up to 31 days).
- No backup job to run. There is no server of ours to lose.

What we still own: our consumers, our ack logic, and handling duplicates.

### Q: How is it different from Kafka and RabbitMQ?

- RabbitMQ: closest in feel. A message is tracked until acked, then it is gone. Pub/Sub fanout is like one RabbitMQ queue per app.
- Kafka: Kafka keeps a log that you re-read from any offset. Pub/Sub tracks each message on its own and has no offsets or partitions to manage. Replay exists as an option, but it is not the normal model.

## Part 2 - The ideal architecture

### Q: What does the ideal design look like?

One topic. One subscription per app. Many pods of the same app share that app's subscription.

    +------------------+
    |  Order service   |   the producer (publisher)
    |  (publishes)     |   knows only the topic name
    +--------+---------+
             |
             |  publish "order placed"
             v
    +------------------+
    |      TOPIC       |   order-events
    |  (broadcast point|   stores nothing for readers itself,
    |   for one kind   |   it copies each message into
    |   of event)      |   every subscription below
    +----+--------+----+
         |        |
         | copy   | copy        this split is called "fan out"
         v        v
    +---------+  +-------------+
    | billing |  |  analytics  |  one subscription per app
    |   -sub  |  |     -sub    |  each keeps its own queue,
    +----+----+  +------+------+  its own acks, its own retries
         |              |
         |  pods share  |  pods share
         v              v
    +---------+    +-----------+
    |Billing  |    |Analytics  |  the consumers
    |pod 1,2,3|    |pod 1,2    |  each message goes to ONE pod
    +---------+    +-----------+  inside the same subscription

Amazon analogy: the order desk shouts "new order" once. The billing team and the analytics team each have their own mailbox, and each gets a full copy. Inside the billing team, three workers share that one mailbox, and each letter is handled by only one of them.

### Q: What is fan out?

One message in, many copies out. The topic copies each message into every subscription. One publish, N copies, where N is the number of subscriptions.

### Q: Does the publisher know who consumes?

No. The publisher knows only the topic. The consumer knows only its subscription. You can add a third app later by adding a subscription, and the publisher code does not change.

### Q: Does a consumer read from the topic?

No. A consumer always reads from a subscription. The topic is only the entry point. The subscription is the queue that holds the messages until they are acked.

## Part 3 - Share or copy

### Q: What does "many consumers on one subscription" mean?

It means the same app scaled up, for example 3 pods of one Spring Boot service. All three listen to the same subscription, and Pub/Sub splits the messages between them. Each message goes to one pod only.

    billing-sub has: m1 m2 m3 m4 m5 m6

    pod 1 gets: m1 m4
    pod 2 gets: m2 m5
    pod 3 gets: m3 m6

This is how we scale a consumer: add pods, nothing else.

### Q: Should two different apps share one subscription to save money?

No. They would split the messages, and each app would miss about half of them. A message acked by billing would be gone for analytics too.

Give each app its own subscription. Then:

- Acks are independent. One app acking does not affect the others.
- Retries are independent. If billing keeps failing on a message, analytics is not affected.
- Backlog is independent. If analytics is down for 2 hours, only its own subscription piles up. Billing keeps running.
- Settings are independent. Each subscription has its own ack deadline, retention and dead-letter topic.

The rule: one app with many pods uses one subscription. Many apps use one subscription each.

## Part 4 - Delivery rules

### Q: What are ack and nack?

- ack: "I processed it, remove it from my queue."
- nack: "I could not process it, send it again now."
- no answer: after the ack deadline (10 seconds by default, 30 in our demo), Pub/Sub assumes the consumer died and sends it again.

### Q: Can a message arrive twice?

Yes. Delivery is at-least-once. A slow ack, a crash after processing but before the ack, or a nack all cause a redelivery. So the consumer must be idempotent: handling the same orderId twice must not charge the customer twice.

### Q: Are messages ordered?

Not by default. Messages can arrive out of order. If order matters (per customer, for example), Pub/Sub has ordering keys, and the producer sets the key. Do not rely on order without it.

## Part 5 - Warnings and cost

- Create the subscription before you publish. A subscription never receives messages published before it existed.
- A topic with no subscriptions drops every message. Publishing succeeds, but nobody gets it.
- An unused subscription keeps storing messages for 7 days and you pay for that. Delete subscriptions you no longer use.
- Never let two different apps share one subscription.
- The first 10 GB per month is free (check the pricing page, as free tiers change). After that, billing is per data volume, and each subscription delivers its own copy, so more subscriptions means more delivered data.

## The code in this module

The lab simulates our toy store: an order service publishes "order placed", and billing and analytics each consume it. Run the steps in this order. This code has not been run yet, because it needs a project with billing.

1. OrderEventsSetup creates the topic and the two subscriptions.
2. OrderEventsProducer publishes three orders.
3. BillingConsumer listens on its own subscription for 60 seconds.
4. AnalyticsConsumer listens on its own subscription for 60 seconds.
5. OrderEventsTeardown deletes everything.

What you should see: both consumers print all three orders. Each got its own copy. Start BillingConsumer twice in two terminals, and the three orders are split between the two instances instead.

Support classes: PubSubConfig holds the names and credentials, and SubscriptionListener holds the shared listening code.

There is also PubSubLifecycleDemo, a single-run proof of two behaviours: a subscription created late misses earlier messages, and a nacked message comes back with the same message id.

All run commands use this form:

    mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._13_pubsub.<ClassName>
