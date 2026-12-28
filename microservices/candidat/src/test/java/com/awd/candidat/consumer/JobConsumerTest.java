package com.awd.candidat.consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class JobConsumerTest {

    @Test
    void displaysTheReceivedMessage(CapturedOutput output) {
        new JobConsumer().recevoirNotification("Nouvelle offre disponible : Java Developer");

        assertThat(output).contains("NOUVELLE NOTIFICATION", "Nouvelle offre disponible : Java Developer");
    }
}
