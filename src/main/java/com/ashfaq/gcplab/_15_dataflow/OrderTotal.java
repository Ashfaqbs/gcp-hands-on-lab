package com.ashfaq.gcplab._15_dataflow;

import java.io.Serializable;
import java.math.BigDecimal;

/** One parsed Kafka message, with tax and total computed - the "little transformation". */
record OrderTotal(String orderId, BigDecimal amount, BigDecimal tax, BigDecimal total) implements Serializable {
}
