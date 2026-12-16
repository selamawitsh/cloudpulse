package com.cloudpulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.cloudpulse.common.ApiException;
import com.cloudpulse.monitor.Monitor;
import com.cloudpulse.monitor.MonitorRepository;
import com.cloudpulse.monitor.MonitorRequest;
import com.cloudpulse.monitor.MonitorResponse;
import com.cloudpulse.monitor.MonitorService;
import com.cloudpulse.monitor.UrlSafetyValidator;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MonitorServiceTest {

    @Mock
    MonitorRepository repository;

    @Mock
    UrlSafetyValidator urlValidator;

    @InjectMocks
    MonitorService service;

    @Test
    void createStartsPendingWithDefaults() {
        when(repository.save(any(Monitor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        MonitorRequest request = new MonitorRequest("My site", "https://example.com", null, null, null, null);

        MonitorResponse response = service.create(UUID.randomUUID(), request);

        assertEquals(Monitor.Status.PENDING, response.status());
        assertEquals(Monitor.Method.GET, response.httpMethod());
        assertEquals(200, response.expectedStatusCode());
        assertEquals(60, response.intervalSeconds());
        assertEquals(10, response.timeoutSeconds());
    }

    @Test
    void otherUsersMonitorLooksLikeNotFound() {
        UUID userId = UUID.randomUUID();
        UUID monitorId = UUID.randomUUID();
        when(repository.findByIdAndUserId(monitorId, userId)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.get(userId, monitorId));

        assertEquals(404, ex.getStatus().value());
    }

    @Test
    void pauseClearsNextCheck() {
        UUID userId = UUID.randomUUID();
        UUID monitorId = UUID.randomUUID();
        Monitor monitor = new Monitor(userId, "API", "https://example.com", Monitor.Method.GET, 200, 60, 10);
        when(repository.findByIdAndUserId(monitorId, userId)).thenReturn(Optional.of(monitor));

        MonitorResponse response = service.pause(userId, monitorId);

        assertEquals(Monitor.Status.PAUSED, response.status());
        assertNull(monitor.getNextCheckAt());
    }

    @Test
    void resumeRestartsChecking() {
        UUID userId = UUID.randomUUID();
        UUID monitorId = UUID.randomUUID();
        Monitor monitor = new Monitor(userId, "API", "https://example.com", Monitor.Method.GET, 200, 60, 10);
        monitor.pause();
        when(repository.findByIdAndUserId(monitorId, userId)).thenReturn(Optional.of(monitor));

        MonitorResponse response = service.resume(userId, monitorId);

        assertEquals(Monitor.Status.PENDING, response.status());
        assertNotNull(monitor.getNextCheckAt());
    }
}
