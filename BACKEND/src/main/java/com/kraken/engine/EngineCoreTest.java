package com.kraken.engine;

import com.kraken.core.engine.EngineCore;
import org.junit.Test;
import org.junit.jupiter.api.Assertions;


public class EngineCoreTest {

    @Test
    public void testStartEngine() {
        EngineCore engineCore = new EngineCore();
        Assertions.assertDoesNotThrow(() -> engineCore.startEngine(), "startEngine should not throw any exceptions");
    }

    @Test
    public void testStopEngine() {
        EngineCore engineCore = new EngineCore();
        Assertions.assertDoesNotThrow(() -> engineCore.stopEngine(), "stopEngine should not throw any exceptions");
    }

    @Test
    public void testAddNumbers() {
        EngineCore engineCore = new EngineCore();
        int result = engineCore.addNumbers(5, 3);
        Assertions.assertEquals(8, result, "The addition result should be 8");
    }

    @Test
    public void testSubtractNumbers() {
        EngineCore engineCore = new EngineCore();
        int result = engineCore.subtractNumbers(5, 3);
        Assertions.assertEquals(2, result, "The subtraction result should be 2");
    }
}
