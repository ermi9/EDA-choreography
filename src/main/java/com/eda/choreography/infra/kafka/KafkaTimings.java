package com.eda.choreography.infra.kafka;

import com.eda.choreography.domain.timing.Timing;
import com.eda.choreography.domain.timing.Timings;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.ProducerListener;

/**
 * Sends timing events to one topic, keyed by run, without waiting for the broker. A send that
 * fails is dropped: a lost timing event costs a gap in a chart, never a step.
 */
public class KafkaTimings implements Timings {

    private static final Logger LOG = LoggerFactory.getLogger(KafkaTimings.class);

    private final KafkaTemplate<String, Timing> template;
    private final String topic;

    public KafkaTimings(KafkaTemplate<String, Timing> template, String topic) {
        this.template = Objects.requireNonNull(template, "template");
        // The template's own listener logs every failed send as an error; here they are expected.
        template.setProducerListener(new ProducerListener<>() {});
        this.topic = Objects.requireNonNull(topic, "topic");
    }

    @Override
    public void record(Timing timing) {
        try {
            template.send(topic, timing.run(), timing).whenComplete((sent, error) -> {
                if (error != null) {
                    LOG.debug("dropped a timing event of {}", timing.run(), error);
                }
            });
        } catch (RuntimeException e) {
            LOG.debug("dropped a timing event of {}", timing.run(), e);
        }
    }
}
