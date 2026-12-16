/**
 * Timing events: small notes of when a step was handed on, picked up, called and answered, so a
 * run's time can be split into waiting, service and engine time. They are sent beside the
 * messages, never inside them: a redelivered message must carry the same trace as the first.
 */
package com.eda.choreography.domain.timing;
