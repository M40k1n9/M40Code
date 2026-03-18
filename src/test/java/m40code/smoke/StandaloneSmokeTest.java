package m40code.smoke;

import org.junit.jupiter.api.Test;
import m40code.engine.chanzi.ChanziEngine;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class StandaloneSmokeTest {

    @Test
    void standaloneProject_startsChanziEngineClasspath() {
        assertNotNull(new ChanziEngine());
    }
}
