package net.bouroumana.ordermanagement;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * A clock tests can move forward: "8 days after delivery" becomes one line.
 * Follows the real time until a test calls advance(); reset() goes back to the real time.
 * Only ever moved forward: some rows are stamped with the real time (@CreationTimestamp),
 * and database constraints such as "expires after creation" must stay true.
 */
public class MutableClock extends Clock {

    private Duration offset = Duration.ZERO;

    public void advance(Duration duration) {
        offset = offset.plus(duration);
    }

    public void reset() {
        offset = Duration.ZERO;
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(offset);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
