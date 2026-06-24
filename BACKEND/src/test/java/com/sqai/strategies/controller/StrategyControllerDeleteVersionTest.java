package com.sqai.strategies.controller;

import com.sqai.strategies.service.StrategyCommentService;
import com.sqai.strategies.service.StrategyService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Field;
import java.security.Principal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StrategyControllerDeleteVersionTest {

    private final StrategyService strategyService = mock(StrategyService.class);
    private final StrategyCommentService commentService = mock(StrategyCommentService.class);

    private StrategyController buildController() {
        StrategyController controller = new StrategyController(strategyService, commentService);
        // Avoid touching audit repository in this controller-focused test.
        try {
            Field auditField = StrategyController.class.getDeclaredField("auditRepository");
            auditField.setAccessible(true);
            auditField.set(controller, null);
        } catch (Exception ignored) {
        }
        return controller;
    }

    @Test
    void deleteVersion_returnsNoContentWhenOnlyVersionDeleted() {
        StrategyController controller = buildController();
        Principal principal = () -> "analyst@sqasa.co";

        when(strategyService.deleteVersion(eq(11L), eq(2), eq("analyst@sqasa.co"), any()))
            .thenReturn(new StrategyService.StrategyVersionDeleteResult(true, false));

        ResponseEntity<?> response = controller.deleteVersion(11L, 2, principal);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    }

    @Test
    void deleteVersion_returnsOkWithStrategyDeletedFlagWhenLastVersionRemoved() {
        StrategyController controller = buildController();
        Principal principal = () -> "analyst@sqasa.co";

        when(strategyService.deleteVersion(eq(11L), eq(1), eq("analyst@sqasa.co"), any()))
            .thenReturn(new StrategyService.StrategyVersionDeleteResult(true, true));

        ResponseEntity<?> response = controller.deleteVersion(11L, 1, principal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getBody());
        assertEquals(true, body.get("strategyDeleted"));
    }
}
